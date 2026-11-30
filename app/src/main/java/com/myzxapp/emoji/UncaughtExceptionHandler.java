package com.myzxapp.emoji;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import com.myzxapp.emoji.R;

/**
 * 全局未捕获异常处理器。
 *
 * <p>用于捕获应用中所有未被 try-catch 处理的异常，
 * 收集崩溃信息后跳转到 {@link CrashReportActivity} 崩溃报告页面进行展示。
 *
 * <p>使用方式：在 Application / Activity 启动时调用 {@link #init(Context)} 即可。
 */
public class UncaughtExceptionHandler implements Thread.UncaughtExceptionHandler {

    /** 系统默认的异常处理器（用于兜底 / 必要时回调） */
    private final Thread.UncaughtExceptionHandler defaultHandler;

    /** 应用级 Context（避免持有 Activity 造成内存泄漏） */
    private final Context context;

    /** 收集到的崩溃信息 */
    private String errorInfo;

    /** 崩溃信息构造器 */
    private StringBuilder sb;

    /** 时间格式化器 */
    private SimpleDateFormat dateFormat;

    // ---------- 崩溃信息中各字段的国际化文本 ----------
    private String title;
    private String timeFormat;
    private String threadLabel;
    private String systemVersionFormat;
    private String modelLabel;
    private String brandLabel;
    private String typeLabel;
    private String messageLabel;
    private String stackLabel;
    private String causedByFormat;

    /** 跳转崩溃报告页的 Intent */
    private Intent intent;

    /** 异常 cause 链遍历时的临时引用 */
    private Throwable cause;

    /** 堆栈字符串输出流 */
    private StringWriter sw;

    /** 堆栈打印 writer */
    private PrintWriter pw;

    /**
     * 私有构造，通过 {@link #init(Context)} 初始化。
     *
     * @param context 任意 Context，内部会自动取 ApplicationContext
     */
    public UncaughtExceptionHandler(Context context) {
        this.context = context.getApplicationContext();
        this.defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
    }

    /**
     * 初始化全局异常处理器。
     *
     * <p>如果当前默认处理器已经是本类实例，则跳过，避免重复设置。
     *
     * @param context 任意 Context
     */
    public static void init(Context context) {
        // 防止重复初始化
        if (Thread.getDefaultUncaughtExceptionHandler() instanceof UncaughtExceptionHandler) {
            return;
        }
        Thread.setDefaultUncaughtExceptionHandler(new UncaughtExceptionHandler(context));
    }

    /**
     * 未捕获异常回调。
     *
     * <p>流程：
     * <ol>
     *     <li>收集崩溃信息（设备、线程、堆栈等）</li>
     *     <li>通过 Intent 跳转到崩溃报告页面展示</li>
     *     <li>若跳转失败（如进程已无法启动 Activity），直接杀掉进程退出</li>
     * </ol>
     *
     * @param thread    发生异常的线程
     * @param throwable 抛出的异常对象
     */
    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        // 收集崩溃信息
        errorInfo = collectErrorInfo(thread, throwable);

        try {
            // 将异常信息放入 Intent 并跳转
            intent = new Intent(context, com.myzxapp.emoji.CrashReportActivity.class);
            intent.putExtra("crash_info", errorInfo);
            intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            context.startActivity(intent);
        } catch (Exception e) {
            // 如果 Activity 启动失败（例如进程已被销毁），则直接退出
            Process.killProcess(Process.myPid());
            System.exit(1);
        }
    }

    /**
     * 收集崩溃详细信息。
     *
     * <p>包含：标题、时间、线程名、系统版本、机型、品牌、
     * 异常类型、异常消息、完整堆栈，以及所有的 cause 链。
     *
     * @param thread    发生异常的线程
     * @param throwable 抛出的异常对象
     * @return 格式化后的崩溃信息字符串
     */
    private String collectErrorInfo(Thread thread, Throwable throwable) {
        sb = new StringBuilder();
        dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());

        // 从资源文件获取国际化文本
        title = context.getString(R.string.crash_report_title);
        timeFormat = context.getString(R.string.crash_time);
        threadLabel = context.getString(R.string.crash_thread);
        systemVersionFormat = context.getString(R.string.crash_system_version);
        modelLabel = context.getString(R.string.crash_model);
        brandLabel = context.getString(R.string.crash_brand);
        typeLabel = context.getString(R.string.crash_type);
        messageLabel = context.getString(R.string.crash_message);
        stackLabel = context.getString(R.string.crash_stack);
        causedByFormat = context.getString(R.string.crash_caused_by);

        // ---------- 头部信息 ----------
        sb.append(title).append("\n");
        sb.append(String.format(timeFormat, dateFormat.format(new Date()))).append("\n");
        sb.append(String.format(threadLabel, thread.getName())).append("\n");
        sb.append(String.format(systemVersionFormat, Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
                .append("\n");
        sb.append(String.format(modelLabel, Build.MODEL)).append("\n");
        sb.append(String.format(brandLabel, Build.BRAND)).append("\n\n");

        // ---------- 异常类型和消息 ----------
        sb.append(String.format(typeLabel, throwable.getClass().getSimpleName())).append("\n");
        sb.append(String.format(messageLabel, throwable.getMessage())).append("\n\n");

        // ---------- 堆栈跟踪 ----------
        sb.append(stackLabel).append("\n");
        sw = new StringWriter();
        pw = new PrintWriter(sw);
        throwable.printStackTrace(pw);
        sb.append(sw.toString());

        // ---------- 如果有 cause，也记录下来 ----------
        cause = throwable.getCause();
        while (cause != null) {
            sb.append("\n")
                    .append(
                            String.format(
                                    causedByFormat,
                                    cause.getClass().getSimpleName(),
                                    cause.getMessage()))
                    .append("\n");
            cause = cause.getCause();
        }

        return sb.toString();
    }
}
