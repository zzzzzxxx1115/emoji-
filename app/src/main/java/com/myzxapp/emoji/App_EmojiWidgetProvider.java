package com.myzxapp.emoji;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.RemoteViews;

import java.io.File;

/**
 * Emoji 桌面小组件 Provider
 *
 * <p>功能说明：
 * <ol>
 *   <li>在桌面创建可点击的小部件，显示一张"爆炸图"（Emoji 平铺效果）图片</li>
 *   <li>点击小部件后启动 {@link WidgetSelectActivity}，让用户设定爆炸图效果并保存</li>
 *   <li>设定完成后，保存的图片会实时显示到该小组件上（用 Bitmap 显示）</li>
 * </ol>
 *
 * <p>图片存储：使用保存在应用私有目录 <code>files/widget/emoji_widget.png</code> 的图片；
 * 若图片不存在（首次添加），则回退显示默认图标。
 */
public class App_EmojiWidgetProvider extends android.appwidget.AppWidgetProvider {

    /** 保存的小部件图片相对路径（应用私有目录下） */
    public static final String WIDGET_IMAGE_PATH = "widget/emoji_widget.png";

    /** 更新小部件的 Action，用于配置界面保存完成后通知刷新 */
    public static final String ACTION_UPDATE_WIDGET =
            "com.myzxapp.emoji.action.UPDATE_WIDGET";

    /** 启动 MainActivity 的 Intent */
    private Intent intent;

    /** 点击小部件时触发的 PendingIntent */
    private PendingIntent pendingIntent;

    /** 小部件视图控制器 */
    private RemoteViews views;

    /** 当前遍历到的小部件 ID */
    private int appWidgetId;

    /**
     * 当小部件被添加到桌面或收到更新广播时调用。
     *
     * @param context          上下文
     * @param appWidgetManager 小部件管理器，用于更新小部件
     * @param appWidgetIds     需要更新的小部件 ID 数组（可能有多个实例）
     */
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            appWidgetId = id;
            updateAppWidget(context, appWidgetManager);
        }
    }

    /** 处理广播：支持自定义 {@link #ACTION_UPDATE_WIDGET} 手动刷新 */
    @Override
    public void onReceive(Context context, Intent receivedIntent) {
        super.onReceive(context, receivedIntent);
        if (receivedIntent != null
                && ACTION_UPDATE_WIDGET.equals(receivedIntent.getAction())) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(
                    new android.content.ComponentName(context, App_EmojiWidgetProvider.class));
            onUpdate(context, manager, ids);
        }
    }

    /**
     * 更新单个小部件。
     *
     * @param context          上下文
     * @param appWidgetManager 小部件管理器
     */
    private void updateAppWidget(Context context, AppWidgetManager appWidgetManager) {
        // 创建 RemoteViews
        views = new RemoteViews(context.getPackageName(), R.layout.app_emoji_widget_layout);

        // 点击小部件 → 进入 WidgetSelectActivity（设定爆炸图）
        intent = new Intent(context, WidgetSelectActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_image, pendingIntent);

        // 读取私有目录中保存的爆炸图；若不存在则显示默认图标
        Bitmap bitmap = loadWidgetBitmap(context);
        if (bitmap != null) {
            views.setImageViewBitmap(R.id.widget_image, bitmap);
        } else {
            views.setImageViewResource(R.id.widget_image, R.mipmap.ic_launcher);
        }

        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    /**
     * 从应用私有目录读取保存的小部件图片。
     *
     * @param context 上下文
     * @return 解析出的 Bitmap；若文件不存在或解析失败返回 null
     */
    private Bitmap loadWidgetBitmap(Context context) {
        File file = new File(context.getFilesDir(), WIDGET_IMAGE_PATH);
        if (!file.exists()) {
            return null;
        }
        try {
            return BitmapFactory.decodeFile(file.getAbsolutePath());
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 供外部（如配置界面）获取小部件图片文件。
     *
     * @param context 上下文
     * @return 指向私有目录中保存的图片文件（可能不存在）
     */
    public static File getWidgetImageFile(Context context) {
        return new File(context.getFilesDir(), WIDGET_IMAGE_PATH);
    }
}