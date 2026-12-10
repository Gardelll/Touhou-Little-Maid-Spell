package com.github.yimeng261.maidspell.bootstrap;

import net.neoforged.fml.jarcontents.JarContents;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.transformation.ClassProcessorProvider;
import net.neoforged.neoforgespi.transformation.ProcessorName;
import net.neoforged.neoforgespi.transformation.SimpleClassProcessor;
import net.neoforged.neoforgespi.transformation.SimpleMethodProcessor;
import net.neoforged.neoforgespi.transformation.SimpleTransformationContext;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * 女仆法术的 hurt 头部插桩 Java coremod。
 *
 * <p>NeoForge 在构建游戏类加载器之前向插件层的 {@link ClassProcessorProvider} 索取类处理器，此时模组清单已确定。
 * 这里扫描清单里每个模组文件（含 Minecraft 本体与嵌套模组）的类头，找出所有直接声明了非抽象
 * {@code hurtServer(ServerLevel, DamageSource, float)} 的 LivingEntity 子类，为它们的 hurtServer 方法头部插入
 * {@code HurtHeadCoremodHooks} 的进入调用，并在每个返回前和异常离开方法时插入退出调用。
 *
 * <p>同一轮扫描还读取除原版、NeoForge 与本模组以外的类的方法体，找出直接改动实体索引（tick 表、UUID 表、
 * 存盘区段等）的写入站点，交给 {@link AnchorWriteSites} 改写为经锚定检查的调用。
 *
 * <p>本类只以字符串引用 Minecraft 与模组主体的类，不会提前加载游戏类；钩子类在模组主体里，
 * 插桩后的方法第一次执行时才由游戏层解析。
 */
public final class HurtHeadCoreMod implements ClassProcessorProvider {
    private static final Logger LOGGER = LoggerFactory.getLogger("MaidSpell/HurtHeadCoreMod");
    private static final ProcessorName HURT_PROCESSOR = new ProcessorName("touhou_little_maid_spell", "hurt_head");
    private static final ProcessorName ANCHOR_PROCESSOR = new ProcessorName("touhou_little_maid_spell", "anchor_index_writes");
    private static final String OBJECT = "java/lang/Object";
    private static final String LIVING_ENTITY = "net/minecraft/world/entity/LivingEntity";
    private static final String HURT_NAME = "hurtServer";
    private static final String HURT_DESC =
            "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z";
    private static final String HOOK_OWNER = "com/github/yimeng261/maidspell/coremod/HurtHeadCoremodHooks";
    private static final String HOOK_ENTER = "maidspell$enterHurtHook";
    private static final String HOOK_ENTER_DESC =
            "(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Ljava/lang/Boolean;";
    private static final String HOOK_EXIT = "maidspell$exitHurtHook";
    private static final String HOOK_EXIT_DESC = "(Lnet/minecraft/world/entity/LivingEntity;)V";
    private static final String HOOK_EXIT_WITH_RESULT = "maidspell$exitHurtHookWithResult";
    private static final String HOOK_EXIT_WITH_RESULT_DESC = "(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/Boolean;)Z";

    @Override
    public void createProcessors(Context context, Collector collector) {
        long start = System.nanoTime();
        HierarchyScan scan = new HierarchyScan();
        int scannedFiles = 0;
        for (ModFileInfo modFileInfo : FMLLoader.getCurrent().getLoadingModList().getModFiles()) {
            scan.scanContents(modFileInfo.getFile().getContents());
            scannedFiles++;
        }
        Set<String> targets = scan.findTargets();
        LOGGER.info("[MaidSpell/Coremod] 扫描 {} 个模组文件、{} 个类，耗时 {} ms，共 {} 个 LivingEntity 子类声明了 hurtServer，将插桩",
                scannedFiles, scan.superClasses.size(), (System.nanoTime() - start) / 1_000_000L, targets.size());
        if (!targets.contains(LIVING_ENTITY.replace('/', '.'))) {
            LOGGER.warn("[MaidSpell/Coremod] 扫描结果里没有 LivingEntity 本体，hurt 头部钩子可能不完整");
        }
        if (LOGGER.isDebugEnabled()) {
            targets.forEach(target -> LOGGER.debug("[MaidSpell/Coremod] hurt 插桩目标: {}", target));
        }
        if (!targets.isEmpty()) {
            collector.add(new HurtMethodProcessor(targets));
        }
        LOGGER.info("[MaidSpell/Coremod] 实体索引写入扫描命中 {} 个类", scan.anchorWriters.size());
        if (!scan.anchorWriters.isEmpty()) {
            collector.add(new AnchorWriterProcessor(scan.anchorWriters));
        }
    }

    /**
     * 只读类头和方法签名，记录父类关系与声明了 hurtServer 的类。
     */
    static final class HierarchyScan {
        private final Map<String, String> superClasses = new HashMap<>();
        private final Set<String> hurtDeclarers = new HashSet<>();
        private final Map<String, Boolean> livingCache = new HashMap<>();
        final Set<String> anchorWriters = new LinkedHashSet<>();

        void scanRoot(Path root) {
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(path -> isScannedClassFile(path.toString()))
                        .forEach(path -> readClass(path, () -> Files.newInputStream(path)));
            } catch (IOException | RuntimeException exception) {
                LOGGER.warn("[MaidSpell/Coremod] 扫描 {} 失败: {}", root, exception.toString());
            }
        }

        void scanContents(JarContents contents) {
            try {
                contents.visitContent((relativePath, resource) -> {
                    if (isScannedClassFile(relativePath)) {
                        readClass(relativePath, resource::open);
                    }
                });
            } catch (RuntimeException exception) {
                LOGGER.warn("[MaidSpell/Coremod] 扫描 {} 失败: {}", contents, exception.toString());
            }
        }

        private static boolean isScannedClassFile(String name) {
            return name.endsWith(".class")
                    && !name.endsWith("module-info.class")
                    && !name.contains("META-INF/versions/");
        }

        private void readClass(Object classFile, ClassBytes bytes) {
            try (InputStream input = bytes.open()) {
                ClassReader reader = new ClassReader(input);
                boolean scanWrites = AnchorWriteSites.isCandidateClass(reader.getClassName());
                IndexAccess access = new IndexAccess();
                reader.accept(new ClassVisitor(Opcodes.ASM9) {
                    private String className;

                    @Override
                    public void visit(int version, int access, String name, String signature,
                                      String superName, String[] interfaces) {
                        if ((access & Opcodes.ACC_INTERFACE) == 0) {
                            this.className = name;
                            superClasses.putIfAbsent(name, superName);
                        }
                    }

                    @Override
                    public MethodVisitor visitMethod(int methodAccess, String name, String descriptor,
                                                     String signature, String[] exceptions) {
                        if (this.className != null
                                && HURT_NAME.equals(name)
                                && HURT_DESC.equals(descriptor)
                                && (methodAccess & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0) {
                            hurtDeclarers.add(this.className);
                        }
                        if (!scanWrites) {
                            return null;
                        }
                        if (AnchorWriteSites.indexesReferencedBy(descriptor)) {
                            access.referencesIndex = true;
                        }
                        return new IndexAccessScanner(access, name.equals("<init>"));
                    }
                }, (scanWrites ? 0 : ClassReader.SKIP_CODE) | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                if (access.directIndexAccess || access.handleOrLifecycleAccess && access.referencesIndex) {
                    this.anchorWriters.add(reader.getClassName().replace('/', '.'));
                }
            } catch (IOException | RuntimeException exception) {
                LOGGER.debug("[MaidSpell/Coremod] 读取 {} 失败: {}", classFile, exception.toString());
            }
        }

        Set<String> findTargets() {
            Set<String> targets = new TreeSet<>();
            for (String className : this.hurtDeclarers) {
                if (isLiving(className)) {
                    targets.add(className.replace('/', '.'));
                }
            }
            return targets;
        }

        /**
         * 沿父类链判断是否为 LivingEntity 或其子类；父类不在扫描范围内（JDK 类或缺失的可选依赖）时按非生物处理。
         */
        private boolean isLiving(String className) {
            List<String> path = new ArrayList<>();
            String current = className;
            Boolean result = null;
            while (result == null) {
                if (current == null || OBJECT.equals(current)) {
                    result = Boolean.FALSE;
                } else if (LIVING_ENTITY.equals(current)) {
                    result = Boolean.TRUE;
                } else {
                    Boolean cached = this.livingCache.get(current);
                    if (cached != null) {
                        result = cached;
                    } else if (path.contains(current)) {
                        result = Boolean.FALSE;
                    } else {
                        path.add(current);
                        current = this.superClasses.get(current);
                    }
                }
            }
            for (String visited : path) {
                this.livingCache.put(visited, result);
            }
            return result;
        }
    }

    @FunctionalInterface
    private interface ClassBytes {
        InputStream open() throws IOException;
    }

    /** 一个类对实体索引的访问情况；只有确实可能改动索引的类才交给改写。 */
    private static final class IndexAccess {
        private boolean directIndexAccess;
        private boolean handleOrLifecycleAccess;
        private boolean referencesIndex;
    }

    private static final class IndexAccessScanner extends MethodVisitor {
        private final IndexAccess access;
        private final boolean constructor;

        private IndexAccessScanner(IndexAccess access, boolean constructor) {
            super(Opcodes.ASM9);
            this.access = access;
            this.constructor = constructor;
        }

        @Override
        public void visitFieldInsn(int opcode, String owner, String field, String descriptor) {
            if (AnchorWriteSites.kind(new FieldInsnNode(opcode, owner, field, descriptor), this.constructor) != null) {
                this.access.directIndexAccess = true;
            }
        }

        @Override
        public void visitLdcInsn(Object value) {
            if (value instanceof Type type && AnchorWriteSites.indexesReferencedBy(type.getDescriptor())) {
                this.access.referencesIndex = true;
            }
        }

        @Override
        public void visitMethodInsn(int opcode, String owner, String method, String descriptor, boolean isInterface) {
            String kind = AnchorWriteSites.kind(new MethodInsnNode(opcode, owner, method, descriptor, isInterface), false);
            if (AnchorWriteSites.indexesOwnedBy(owner) || AnchorWriteSites.indexesReferencedBy(descriptor)) {
                this.access.referencesIndex = true;
            }
            // 只挑出确有 VarHandle、反射查找或客户端移除调用的类：无差别重算栈帧会解析到没加载的可选依赖。
            if (opcode != Opcodes.INVOKESPECIAL && AnchorWriteSites.selectsClass(kind)) {
                this.access.handleOrLifecycleAccess = true;
            }
        }
    }

    private static final class AnchorWriterProcessor extends SimpleClassProcessor {
        private final Set<Target> targets = new HashSet<>();

        private AnchorWriterProcessor(Set<String> classNames) {
            for (String className : classNames) {
                this.targets.add(new Target(className));
            }
        }

        @Override
        public void transform(ClassNode classNode, SimpleTransformationContext context) {
            AnchorWriteSites.rewrite(classNode);
        }

        @Override
        public Set<Target> targets() {
            return this.targets;
        }

        @Override
        public ProcessorName name() {
            return ANCHOR_PROCESSOR;
        }
    }

    private static final class HurtMethodProcessor extends SimpleMethodProcessor {
        private final Set<Target> targets = new HashSet<>();

        private HurtMethodProcessor(Set<String> classNames) {
            for (String className : classNames) {
                this.targets.add(new Target(className, HURT_NAME, HURT_DESC));
            }
        }

        @Override
        public void transform(MethodNode methodNode, SimpleTransformationContext context) {
            String className = context.type().getClassName();
            try {
                if (instrumentHurt(methodNode)) {
                    LOGGER.debug("[MaidSpell/Coremod] 已插桩 hurt: {}", className);
                }
            } catch (RuntimeException exception) {
                LOGGER.error("[MaidSpell/Coremod] 插桩 {} 的 hurt 失败", className, exception);
            }
        }

        @Override
        public Set<Target> targets() {
            return this.targets;
        }

        @Override
        public ProcessorName name() {
            return HURT_PROCESSOR;
        }
    }

    static boolean instrumentHurt(MethodNode methodNode) {
        if ((methodNode.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0 || hasEnterHook(methodNode)) {
            return false;
        }
        injectExit(methodNode);
        injectExceptionExit(methodNode);
        injectHead(methodNode);
        methodNode.maxStack += 4;
        return true;
    }

    private static boolean hasEnterHook(MethodNode methodNode) {
        for (AbstractInsnNode instruction : methodNode.instructions) {
            if (instruction instanceof MethodInsnNode methodInsn
                    && methodInsn.getOpcode() == Opcodes.INVOKESTATIC
                    && HOOK_OWNER.equals(methodInsn.owner)
                    && HOOK_ENTER.equals(methodInsn.name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 方法头部：进入钩子返回非 null 时先退出钩子再直接返回该值，返回 null 时继续执行原方法体。
     */
    private static void injectHead(MethodNode methodNode) {
        LabelNode continueLabel = new LabelNode();
        InsnList injection = new InsnList();
        injection.add(new VarInsnNode(Opcodes.ALOAD, 0));
        injection.add(new VarInsnNode(Opcodes.ALOAD, 2));
        injection.add(new VarInsnNode(Opcodes.FLOAD, 3));
        injection.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK_ENTER, HOOK_ENTER_DESC, false));
        injection.add(new InsnNode(Opcodes.DUP));
        injection.add(new JumpInsnNode(Opcodes.IFNULL, continueLabel));
        injection.add(new VarInsnNode(Opcodes.ALOAD, 0));
        injection.add(new InsnNode(Opcodes.SWAP));
        injection.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK_EXIT_WITH_RESULT, HOOK_EXIT_WITH_RESULT_DESC, false));
        injection.add(new InsnNode(Opcodes.IRETURN));
        injection.add(continueLabel);
        injection.add(new InsnNode(Opcodes.POP));
        methodNode.instructions.insert(injection);
    }

    /**
     * 原方法体的每个 IRETURN 前调用退出钩子，维持重入计数平衡。
     */
    private static void injectExit(MethodNode methodNode) {
        for (AbstractInsnNode instruction : methodNode.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                InsnList exitInjection = new InsnList();
                exitInjection.add(new VarInsnNode(Opcodes.ALOAD, 0));
                exitInjection.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK_EXIT, HOOK_EXIT_DESC, false));
                methodNode.instructions.insertBefore(instruction, exitInjection);
            }
        }
    }

    /**
     * 用覆盖整个原方法体的 catch-all 包住它：任何异常离开方法前调用退出钩子再原样抛出。
     * 处理器排在异常表末尾，方法内部自己的 catch 优先匹配，被内部吞掉的异常不会触发退出。
     */
    private static void injectExceptionExit(MethodNode methodNode) {
        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();
        methodNode.instructions.insert(start);
        methodNode.instructions.add(end);
        InsnList handlerInjection = new InsnList();
        handlerInjection.add(handler);
        handlerInjection.add(new VarInsnNode(Opcodes.ALOAD, 0));
        handlerInjection.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK_EXIT, HOOK_EXIT_DESC, false));
        handlerInjection.add(new InsnNode(Opcodes.ATHROW));
        methodNode.instructions.add(handlerInjection);
        methodNode.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, null));
    }
}
