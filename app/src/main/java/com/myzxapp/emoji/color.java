package com.myzxapp.emoji;

import android.graphics.Color;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.slider.Slider;

/**
 * 颜色选择器：用 4 个 Slider 分别控制 A / R / G / B 四个通道，实时合成颜色。
 *
 * <p>核心职责：
 * <ul>
 *     <li>初始化 4 个滑块（范围、步长、滑块高度）</li>
 *     <li>监听滑块变化，实时合成 ARGB 颜色</li>
 *     <li>将颜色同步到卡片背景、文字颜色，并通过回调抛给外部</li>
 * </ul>
 *
 * <p>改动说明：
 * <ul>
 *     <li>新增 {@link #getColor()} 返回当前颜色码</li>
 *     <li>新增 {@link #setOnColorChangeListener} 回调，实时把颜色抛给外部</li>
 * </ul>
 */
public class color {

    /**
     * 颜色变化回调接口。
     * <p>当任意一个滑块的值发生变化时触发，用于将最新颜色通知给外部（如 Emoji 背景）。
     */
    public interface OnColorChangeListener {
        /**
         * 颜色变化时回调。
         *
         * @param color 最新的 ARGB 颜色值
         */
        void onColorChanged(int color);
    }

    // ==================== 视图引用 ====================

    /** A（透明度）通道滑块 */
    private Slider seekbarA;

    /** R（红色）通道滑块 */
    private Slider seekbarR;

    /** G（绿色）通道滑块 */
    private Slider seekbarG;

    /** B（蓝色）通道滑块 */
    private Slider seekbarB;

    /** 用于展示当前颜色预览的卡片 */
    private MaterialCardView colorCard;

    /** 用于展示颜色码文字（颜色随当前颜色变化）的按钮 */
    private MaterialButton text;

    // ==================== 回调 ====================

    /** 外部注册的颜色变化监听器 */
    private OnColorChangeListener colorChangeListener;

    // ==================== 构造 / 初始化 ====================

    /**
     * 构造颜色选择器。
     *
     * @param seekBarA 透明度滑块
     * @param seekBarR 红色通道滑块
     * @param seekBarG 绿色通道滑块
     * @param seekBarB 蓝色通道滑块
     * @param card     颜色预览卡片
     */
    public color(Slider seekBarA,
                 Slider seekBarR,
                 Slider seekBarG,
                 Slider seekBarB,
                 MaterialCardView card) {
        this.seekbarA = seekBarA;
        this.seekbarR = seekBarR;
        this.seekbarG = seekBarG;
        this.seekbarB = seekBarB;
        this.colorCard = card;
    }

    /**
     * 设置颜色变化回调。
     *
     * @param listener 颜色变化监听器
     */
    public void setOnColorChangeListener(OnColorChangeListener listener) {
        this.colorChangeListener = listener;
    }

    // ==================== 对外 API ====================

    /**
     * 获取当前颜色码。
     *
     * @return 由 4 个滑块当前值合成的 ARGB 颜色
     */
    public int getColor() {
        return Color.argb(
                (int) seekbarA.getValue(),
                (int) seekbarR.getValue(),
                (int) seekbarG.getValue(),
                (int) seekbarB.getValue());
    }

    /**
     * 启动颜色选择器。
     * <p>会统一初始化 4 个滑块的取值范围、滑块高度、步长并注册监听，
     * 最后同步一次当前颜色。
     */
    public void start() {
        // 取值范围 0 ~ 255
        seekbarA.setValueTo(255);
        seekbarR.setValueTo(255);
        seekbarG.setValueTo(255);
        seekbarB.setValueTo(255);

        // 滑块高度（视觉样式）
        seekbarA.setThumbHeight(23);
        seekbarR.setThumbHeight(23);
        seekbarG.setThumbHeight(23);
        seekbarB.setThumbHeight(23);

        // 步长 1，保证可以精确到每个整数
        seekbarA.setStepSize(1);
        seekbarR.setStepSize(1);
        seekbarG.setStepSize(1);
        seekbarB.setStepSize(1);

        // 注册滑块变化监听
        seekbarA.addOnChangeListener(seekBarChangeListener);
        seekbarR.addOnChangeListener(seekBarChangeListener);
        seekbarG.addOnChangeListener(seekBarChangeListener);
        seekbarB.addOnChangeListener(seekBarChangeListener);

        // 初始化时同步一次颜色（触发卡片 / 文字 / 外部回调）
        applyColor(getColor());
    }

    // ==================== 内部监听 ====================

    /**
     * 4 个滑块共用的变化监听器。
     * <p>任意滑块滑动时都会重新合成颜色并应用。
     */
    public final Slider.OnChangeListener seekBarChangeListener =
            new Slider.OnChangeListener() {
                @Override
                public void onValueChange(Slider slider, float value, boolean fromUser) {
                    applyColor(getColor());
                }
            };

    // ==================== 内部逻辑 ====================

    /**
     * 内部统一处理颜色变更：
     * <ol>
     *     <li>更新预览卡片背景色</li>
     *     <li>更新文字颜色</li>
     *     <li>通知外部监听器</li>
     * </ol>
     *
     * @param color 最新的 ARGB 颜色
     */
    private void applyColor(int color) {
        if (colorCard != null) {
            colorCard.setCardBackgroundColor(color);
        }
        if (text != null) {
            text.setTextColor(color);
        }
        if (colorChangeListener != null) {
            colorChangeListener.onColorChanged(color);
        }
    }
}