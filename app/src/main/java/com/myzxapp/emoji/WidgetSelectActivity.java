package com.myzxapp.emoji;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.emoji2.text.EmojiCompat;

import com.myzxapp.emoji.databinding.ActivityWidgetSelectBinding;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * 桌面小组件配置界面：设定"爆炸图"效果并保存。
 *
 * <p>功能说明：
 * <ol>
 *   <li>展示一个用 {@link EmojiBackgroundDrawable} 实时生成的"爆炸图"（Emoji 随机平铺）预览</li>
 *   <li>点击"保存"按钮时，把当前预览通过 {@link EmojiBackgroundDrawable#toBitmap()} 导出为 Bitmap</li>
 *   <li>将 Bitmap 保存到应用私有目录（{@link App_EmojiWidgetProvider#WIDGET_IMAGE_PATH}）</li>
 *   <li>发送广播通知小组件用这张 Bitmap 刷新，随后关闭本界面</li>
 * </ol>
 */
public class WidgetSelectActivity extends AppCompatActivity {

    /** 视图绑定 */
    private ActivityWidgetSelectBinding binding;

    /** 爆炸图（Emoji 平铺背景）Drawable */
    private EmojiBackgroundDrawable emojiDrawable;

    /** 保存文件大小（正方形像素） */
    private static final int IMAGE_SIZE = 512;

    /** 是否已有一次成功的布局（用于保证保存时 bitmap 里含 Emoji） */
    private volatile boolean layoutReady = false;

    /** 是否在布局完成后自动执行保存 */
    private volatile boolean pendingSave = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 视图绑定
        binding = ActivityWidgetSelectBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // 初始化 EmojiCompat，保证新 Emoji 能正常显示
        try {
            if (EmojiCompat.get().getLoadState() != EmojiCompat.LOAD_STATE_SUCCEEDED) {
                EmojiCompat.get(); // 触发初始化（幂等）
            }
        } catch (Throwable ignored) {
            // 初始化失败不影响后续使用
        }

        // 创建爆炸图 Drawable 并挂到预览 ImageView 上
        emojiDrawable = new EmojiBackgroundDrawable(this);
        emojiDrawable.setBackgroundColor(Color.TRANSPARENT);
        // 布局完成时标记 ready；若有挂起的保存请求则自动执行保存
        emojiDrawable.setOnLayoutCompleteListener(
                (total, placed) -> {
                    layoutReady = true;
                    if (pendingSave) {
                        pendingSave = false;
                        performSave();
                    }
                });
        binding.previewImage.setImageDrawable(emojiDrawable);

        // 点击预览 → 重新随机刷新爆炸图
        binding.previewImage.setOnClickListener(
                v -> {
                    if (emojiDrawable != null) {
                        emojiDrawable.refreshLayout();
                    }
                });

        // 保存按钮
        binding.btnSave.setOnClickListener(v -> requestSave());
    }

    /** 触发保存：布局未完成则挂起待布局完成后再保存。 */
    private void requestSave() {
        ensureBounds();
        if (layoutReady) {
            performSave();
        } else {
            pendingSave = true;
            toast(R.string.widget_save_generating);
        }
    }

    /**
     * 将当前爆炸图导出为 Bitmap 并保存到应用私有目录，随后刷新小组件并返回。
     */
    private void performSave() {
        Bitmap bitmap = emojiDrawable.toBitmap();
        if (bitmap == null) {
            toast(R.string.widget_save_fail_no_bitmap);
            return;
        }

        // 目标文件：files/widget/emoji_widget.png
        File dir = new File(getFilesDir(), "widget");
        if (!dir.exists() && !dir.mkdirs()) {
            toast(R.string.widget_save_fail_dir);
            return;
        }
        File file = new File(dir, "emoji_widget.png");

        try (OutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            toast(getString(R.string.widget_save_fail_io, e.getMessage()));
            return;
        }

        // 保存成功：通知小组件刷新
        notifyWidgetUpdate();

        toast(R.string.widget_save_ok);
        finish();
    }

    /**
     * 若 Drawable 尚未设置有效 bounds，则手动 setBounds 一次，
     * 通过 onBoundsChange 同步刷新 viewWidth/viewHeight 并触发布局计算。
     */
    private void ensureBounds() {
        if (emojiDrawable == null) {
            return;
        }
        int w = binding.previewImage.getWidth();
        int h = binding.previewImage.getHeight();
        if (w <= 0) w = IMAGE_SIZE;
        if (h <= 0) h = IMAGE_SIZE;

        // getIntrinsicWidth 对自定义 Drawable 恒为 -1，因此这里统一重新 setBounds，
        // 保证 onBoundsChange 触发并记录当前尺寸。
        android.graphics.Rect cur = emojiDrawable.getBounds();
        if (cur.width() != w || cur.height() != h) {
            emojiDrawable.setBounds(0, 0, w, h);
        }
    }

    /** 发送广播通知小组件刷新（用保存的 Bitmap 显示）。 */
    private void notifyWidgetUpdate() {
        Intent update = new Intent(App_EmojiWidgetProvider.ACTION_UPDATE_WIDGET);
        update.setPackage(getPackageName());
        update.setComponent(new ComponentName(this, App_EmojiWidgetProvider.class));
        sendBroadcast(update);
    }

    /** 封装 Toast：短时间显示字符串资源 */
    private void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show();
    }

    /** 封装 Toast：短时间显示字符串文本 */
    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (emojiDrawable != null) {
            emojiDrawable.release();
            emojiDrawable = null;
        }
        this.binding = null;
    }
}