package com.example.springbootstartup;

/**
 * 启动流程日志，供带注释的 Spring 源码调用。
 *
 * <p>直接输出到控制台：启动早期日志系统还没有初始化，用 Logger 会丢失前几步。
 */
public final class StartupLog {

    /**
     * 是否输出细节日志，默认关闭。开启方式：-Dstartup.log.detail=true
     */
    private static final boolean DETAIL = Boolean.getBoolean("startup.log.detail");

    private StartupLog() {
    }

    /**
     * 主流程日志，始终输出。
     */
    public static void step(int no, String message) {
        System.out.println(String.format("【启动%02d】%s", no, message));
    }

    /**
     * 细节日志：每个配置类、每个 Bean 都会输出一次，数量较多。
     */
    public static void detail(int no, String message) {
        if (DETAIL) {
            System.out.println(String.format("    【启动%02d】%s", no, message));
        }
    }

}
