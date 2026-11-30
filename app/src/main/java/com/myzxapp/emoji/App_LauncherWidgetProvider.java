package com.myzxapp.emoji;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.util.Random;

/**
 * 应用启动器小部件Provider
 *
 * 功能说明：
 * 1. 在桌面创建可点击的小部件
 * 2. 点击小部件后启动MainActivity
 * 3. 支持用户通过WidgetSelectActivity自定义小部件图标
 *
 * 使用流程：
 * 1. 用户在桌面添加小部件
 * 2. 系统调用onUpdate()方法初始化小部件
 * 3. 用户点击小部件时，通过PendingIntent启动MainActivity
 * 4. 用户通过WidgetSelectActivity选择图片后，小部件图标会被更新
 */
public class App_LauncherWidgetProvider extends android.appwidget.AppWidgetProvider {

    /** 启动 MainActivity 的 Intent */
    private Intent intent;

    /** 点击小部件时触发的 PendingIntent */
    private PendingIntent pendingIntent;

    /** 小部件视图控制器 */
    private RemoteViews views;

    /** 当前遍历到的小部件 ID */
    private int appWidgetId;

    /**
     * 当小部件被添加到桌面时调用
     * 每个小部件实例都会触发此方法
     *
     * @param context   上下文
     * @param appWidgetManager  小部件管理器，用于更新小部件
     * @param appWidgetIds  需要更新的小部件ID数组（可能有多个实例）
     */
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        // 遍历每个小部件实例
        for (int i = 0; i < appWidgetIds.length; i++) {
            appWidgetId = appWidgetIds[i];

            // 创建启动MainActivity的Intent
            intent = new Intent(context, MainActivity.class);
            // 设置标志：开启新任务栈，并清除栈顶Activity
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

            // 创建PendingIntent，用于在点击小部件时执行启动Activity的操作
            // PendingIntent.FLAG_UPDATE_CURRENT: 如果已存在则更新
            // PendingIntent.FLAG_IMMUTABLE: 不可变的PendingIntent（Android 12+要求）
            pendingIntent = PendingIntent.getActivity(
                    context,
                    0,  // 请求码，设为0
                    intent, // 要执行的Intent
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            // 创建RemoteViews对象，用于控制小部件的视图
            views = new RemoteViews(context.getPackageName(), R.layout.app_widget_layout);

            // 设置点击事件：点击widget_icon控件时触发PendingIntent
            views.setOnClickPendingIntent(R.id.widget_icon, pendingIntent);

            // 随机生成一个 Emoji 并设置到 TextView 上
            int idx = new Random().nextInt(EmojiBackgroundDrawable.EMOJI_LIST.length);
            views.setTextViewText(R.id.widget_icon, EmojiBackgroundDrawable.EMOJI_LIST[idx]);

            // 更新小部件
            appWidgetManager.updateAppWidget(appWidgetId, views);
        }
    }
}