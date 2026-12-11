package com.github.yimeng261.maidspell.stagewright.support;

import javax.management.ObjectName;
import java.lang.management.ManagementFactory;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 本进程里已经加载的类。用虚拟机的诊断命令列出，只比对名字：
 * 按名字去问类加载器会把还没加载的类加载进来，结果就不可信了。
 */
public final class LoadedClasses {
    private static final Pattern CLASS_NAME = Pattern.compile("[A-Za-z_][\\w$]*(?:\\.[\\w$]+)+");

    private LoadedClasses() {
    }

    /** 已加载的类里名字以任一前缀开头的那些（含内部类与匿名类）。 */
    public static Set<String> withPrefix(String... prefixes) {
        Set<String> out = new TreeSet<>();
        Matcher matcher = CLASS_NAME.matcher(hierarchy());
        while (matcher.find()) {
            String name = matcher.group();
            for (String prefix : prefixes) {
                if (name.startsWith(prefix)) {
                    out.add(name);
                    break;
                }
            }
        }
        return out;
    }

    private static String hierarchy() {
        try {
            return (String) ManagementFactory.getPlatformMBeanServer().invoke(
                    new ObjectName("com.sun.management:type=DiagnosticCommand"), "vmClassHierarchy",
                    new Object[]{new String[0]}, new String[]{String[].class.getName()});
        } catch (Exception e) {
            throw new IllegalStateException("列不出已加载的类", e);
        }
    }
}
