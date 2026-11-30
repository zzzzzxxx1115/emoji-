package com.myzxapp.emoji;

import android.app.Activity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import androidx.core.view.WindowCompat;

/**
 * 窗口 Insets（系统栏）相关工具类。
 *
 * <p>提供一键配置「完全隐藏状态栏 + 导航栏」的全屏沉浸式布局能力，
 * 常用于游戏、播放器、表情包背景等需要全屏展示的场景。
 *
 * <p>本类为纯工具类，禁止实例化。
 */
public final class WindowInsetsUtils {

    /** 目标 Activity */
    private static Activity sActivity;

    /** 根布局 */
    private static View sRootView;

    /** 窗口对象 */
    private static Window sWindow;

    /** WindowInsets 控制器 */
    private static WindowInsetsController sController;

    /** 窗口属性 */
    private static WindowManager.LayoutParams sLayoutParams;

    /** 私有构造，防止实例化工具类 */
    private WindowInsetsUtils() {
    }

    /**
     * 一键配置「完全隐藏状态栏和导航栏」的全屏沉浸式布局。
     *
     * <p>具体做的事：
     * <ol>
     *     <li>让内容延伸到系统栏区域（关键，否则即使隐藏了状态栏也铺不满全屏）</li>
     *     <li>完全隐藏状态栏</li>
     *     <li>完全隐藏导航栏（含全面屏手势下底部的指示条）</li>
     *     <li>适配刘海屏（允许布局延伸到挖孔区域）</li>
     * </ol>
     *
     * @param activity 目标 Activity，为 null 时直接返回
     * @param rootView 根布局（一般是 {@code binding.getRoot()}），为 null 时直接返回
     */
    public static void setupImmersiveWithIme(Activity activity, View rootView) {
        // ---------- 参数校验 ----------
        sActivity = activity;
        sRootView = rootView;
        if (sActivity == null || sRootView == null) {
            return;
        }

        sWindow = sActivity.getWindow();
        if (sWindow == null) {
            return;
        }

        // ---------- 1. 让内容延伸到系统栏区域 ----------
        // 关键一步，否则即使 hide 掉系统栏，内容也铺不满全屏
        WindowCompat.setDecorFitsSystemWindows(sWindow, false);

        // ---------- 2. 完全隐藏状态栏和导航栏 ----------
        sWindow.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        sController = sWindow.getInsetsController();
        if (sController != null) {
            // 隐藏状态栏 + 导航栏（导航栏即全面屏手势下的底部指示条）
            sController.hide(WindowInsets.Type.systemBars());
            // 用户从屏幕边缘滑动时，系统栏临时显示，随后自动隐藏
            sController.setSystemBarsBehavior(
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }

        // ---------- 3. 刘海屏适配 ----------
        sLayoutParams = sWindow.getAttributes();
        sLayoutParams.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        sWindow.setAttributes(sLayoutParams);
    }
}