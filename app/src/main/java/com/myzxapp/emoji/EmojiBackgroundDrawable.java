package com.myzxapp.emoji;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.text.Spanned;
import android.text.TextPaint;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.emoji2.text.EmojiCompat;
import androidx.emoji2.text.EmojiSpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 自定义 Drawable：在背景上随机平铺 Emoji，并支持动态设置背景颜色。
 *
 * <p>使用 Emoji2（EmojiCompat）解决新 Emoji 在旧系统上显示空白的问题。 由于 {@link Canvas#drawText(CharSequence, int,
 * int, float, float)} 无法自动渲染 {@link EmojiCompat#process(CharSequence)} 返回的 {@link Spanned} （其中的
 * {@link EmojiSpan} 会被忽略导致绘制空白），因此这里手动处理并绘制 EmojiSpan。
 *
 * <p>排放参数参考 {@code BubbleBackgroundView}：
 *
 * <ul>
 *   <li>最多 {@link #MAX_BUBBLES} 个 Emoji
 *   <li>每个 Emoji 最多尝试 {@link #PLACE_TRIES} 次
 *   <li>半径范围 {@code [mMinRadius, mMaxRadius]}，其中 {@code mMaxRadius = min(w, h)/8}
 *   <li>气泡间距用固定 dp 的 padding（负值表示允许重叠）
 *   <li>半径先随机，再夹紧到不超出边界
 * </ul>
 *
 * <p><b>线程模型：</b>所有布局计算都在单线程 {@link #executor} 中完成， 每次提交前先递增 {@link #layoutGeneration}（代次），计算完成后通过
 * {@link Handler} 切回主线程；应用结果前校验代次是否仍为最新， 从而避免旧任务覆盖新结果，也避免使用 {@code Future.get()} 造成排队阻塞。
 */
public class EmojiBackgroundDrawable extends Drawable {

    private static final String TAG = "EmojiBackgroundDrawable";

    // ==================== 配置常量（参考 BubbleBackgroundView） ====================

    /** 最多放置的 Emoji 数量 */
    private static final int MAX_BUBBLES = 2000;

    /** 每个 Emoji 尝试放置的最大次数 */
    private static final int PLACE_TRIES = 20;

    /** 气泡间距（dp），负值表示允许重叠。参考 BubbleBackgroundView 的 -4dp */
    private static final float PADDING_DP = -3.5f;

    /** Emoji 最小半径（dp） */
    private static final float MIN_RADIUS_DP = 6f;

    /** Emoji 最大半径占屏幕短边的比例（{@code min(w,h)/8 = 0.125}） */
    private static final float MAX_RADIUS_DIVISOR = 8f;

    /** 碰撞检测空间网格的单元格大小（dp）。用于把 O(n²) 降到接近 O(n) */
    private static final float GRID_CELL_DP = 24f;

    // ==================== Emoji 数据源 ====================

    /** 所有可用 Emoji（直接使用 Emoji 字符，源文件需为 UTF-8 编码） */
    public static final String[] EMOJI_LIST = {
        // 笑脸 / 开心
        "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "🙂", "🙃",
        "🫠", "😉", "😊", "😇", "🥰", "😍", "🤩", "😘", "😗", "☺️",
        "😚", "😙", "🥲", "😋", "😛", "😜", "🤪", "😝", "🤑", "🤗",
        "🤭", "🫢", "🫣", "🤫", "🤔", "🫡", "🤐", "🤨", "😐", "😑",
        "😶", "🫥", "😶‍🌫️", "😏", "😒", "🙄", "😬", "🫨", "🫪", "🫫",
        "🙂‍↔️", "🙂‍↕️",

        // 睡觉 / 疲惫 / 不适
        "😌", "😔", "😪", "😴", "🤤", "😮‍💨", "🥱", "😵", "😵‍💫", "🤯",
        "🥴", "🥵", "🥶", "😷", "🤒", "🤕", "🤢", "🤮", "🤧", "🫩",

        // 搞怪 / 特殊脸
        "🤠", "🥳", "😎", "🥸", "🤓", "🧐", "🤡", "👻", "💩", //"👽", "🤖",
        //"😈", "👿", "👹", "👺", "💀", "☠️", "🎃",

        // 难过 / 担心 / 哭
        "☹️", "🙁", "😕", "🫤", "😟", "😞", "😖", "😣", "😢", "😭",
        "😥", "😓", "😩", "😫", "🥺", "🥹",

        // 惊讶 / 害怕
        "😮", "😯", "😲", "😳", "😦", "😧", "😨", "😰", "😱",

        // 生气
        "😠", "😡", "😤", "🤬",

        // 猫脸（黄色系）
        "😺", "😸", "😹", "😻", "😼", "😽", "🙀", "😿", "😾",

        // 符号 / 心情
        "💦", "💨", "💢", "💤", "💫", "⭐️", "🌟", "✨", "⚡️", "💥",
        //"💯", "❗️", "❓", "‼️", "⁉️"
    };

    // ==================== 成员变量 ====================

    /** 应用级 Context，避免内存泄漏 */
    private final Context context;

    /** 屏幕密度 */
    private final float density;

    /** 绘制 Emoji 用的画笔（带抗锯齿） */
    private final TextPaint emojiPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    /** 主线程 Handler，用于将结果切回主线程 */
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    /** 单线程执行器，用于异步计算布局 */
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    /**
     * 布局代次。每提交一次新的布局任务就 +1；任务计算完成后， 只有携带的代次与当前值一致时才允许应用到绘制列表。
     *
     * <p>使用 {@link AtomicInteger} 保证在多线程环境下的可见性与原子性。
     */
    private final AtomicInteger layoutGeneration = new AtomicInteger(0);

    /** 当前已放置的 Emoji 列表（仅主线程读写） */
    private final List<EmojiItem> emojis = new ArrayList<>();

    /** 布局计算线程使用的随机数生成器（仅计算线程访问） */
    private final Random random = new Random();

    /** 空间网格：key = cellKey(col,row)，value = 该单元格内的 emoji 列表（仅计算线程访问） */
    private final Map<Long, List<EmojiItem>> grid = new HashMap<>();

    /** 计算过程中临时收集的结果列表（仅计算线程访问） */
    private final List<EmojiItem> pendingItems = new ArrayList<>();

    /** 最小半径（px） */
    private float mMinRadius;

    /** 最大半径（px） */
    private float mMaxRadius;

    /** 气泡间距（px，负值允许重叠） */
    private float mPadding;

    /** 网格单元尺寸（px） */
    private float mGridCellSize;

    /** 视图宽度 */
    private int viewWidth;

    /** 视图高度 */
    private int viewHeight;

    /** 网格列数 */
    private int gridCols;

    /** 网格行数 */
    private int gridRows;

    /** 最近一次提交的布局任务，仅用于 release() 时尝试取消 */
    private volatile Future<?> currentLayoutTask;

    /** 布局完成监听器 */
    private OnLayoutCompleteListener layoutCompleteListener;

    /** 当前背景颜色（ARGB） */
    private int backgroundColor;

    /** EmojiCompat 初始化状态监听器，初始化完成后触发重绘 */
    private EmojiCompat.InitCallback emojiInitCallback;

    /** {@link #processEmoji} 出错时只弹一次 Toast，避免刷屏 */
    private boolean emojiProcessErrorShown = false;

    /** 是否已释放。释放后不再提交新任务、不再应用结果 */
    private volatile boolean released = false;

    // ==================== 构造 ====================

    /**
     * 构造 Emoji 背景 Drawable。
     *
     * @param context 任意 Context，内部自动取 ApplicationContext
     */
    public EmojiBackgroundDrawable(Context context) {
        this.context = context.getApplicationContext();
        this.density = context.getResources().getDisplayMetrics().density;
        mMinRadius = MIN_RADIUS_DP * density;
        mPadding = PADDING_DP * density;
        mGridCellSize = GRID_CELL_DP * density;
        emojiPaint.setTextAlign(Paint.Align.CENTER);

        int bg;
        try {
            bg = ContextCompat.getColor(context, R.color.rootBackgroundColor);
        } catch (Throwable t) {
            bg = Color.BLACK;
        }
        backgroundColor = bg;

        // 注册 EmojiCompat 初始化回调：初始化完成 / 失败时重绘一次
        registerEmojiCompatCallback();
    }

    /**
     * @return 应用级 Context
     */
    private Context getContext() {
        return context;
    }

    /**
     * 设置布局完成监听器。
     *
     * @param listener 布局完成回调
     */
    public void setOnLayoutCompleteListener(OnLayoutCompleteListener listener) {
        this.layoutCompleteListener = listener;
    }

    // ==================== Toast 辅助 ====================

    /**
     * 在主线程弹 Toast（短提示）。
     *
     * @param msg 提示内容
     */
    private void toast(String msg) {
        mainHandler.post(() -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show());
    }

    // ==================== EmojiCompat ====================

    /**
     * 注册 EmojiCompat 初始化回调。
     *
     * <p>EmojiCompat 的初始化是异步的。如果应用启动时立刻绘制，可能还处于 LOADING 状态，此时 {@code process()}
     * 不会生效。注册回调后，在初始化成功时主动重绘一次。
     */
    private void registerEmojiCompatCallback() {
        try {
            EmojiCompat emojiCompat = EmojiCompat.get();
            emojiInitCallback =
                    new EmojiCompat.InitCallback() {
                        @Override
                        public void onInitialized() {
                            toast(getContext().getString(R.string.emoji_compat_init_ok));
                            mainHandler.post(EmojiBackgroundDrawable.this::invalidateSelf);
                        }

                        @Override
                        public void onFailed(Throwable throwable) {
                            toast(
                                    getContext()
                                            .getString(R.string.emoji_compat_init_fail, throwable));
                        }
                    };
            emojiCompat.registerInitCallback(emojiInitCallback);
        } catch (Throwable t) {
            // EmojiCompat 未初始化或依赖缺失时，忽略即可
            toast(getContext().getString(R.string.emoji_compat_callback_register_fail, t));
        }
    }

    /**
     * @return EmojiCompat 是否已成功加载并可用
     */
    private boolean isEmojiCompatReady() {
        try {
            return EmojiCompat.get().getLoadState() == EmojiCompat.LOAD_STATE_SUCCEEDED;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 用 EmojiCompat 处理 Emoji 字符串。
     *
     * <p>如果 EmojiCompat 已就绪，返回带 {@link EmojiSpan} 的 {@link Spanned}； 否则返回原始字符串，保证不会崩溃。
     *
     * @param emoji 原始 Emoji 字符串
     * @return 处理后的 CharSequence，保证非 null
     */
    private CharSequence processEmoji(String emoji) {
        if (emoji == null) {
            return "";
        }
        if (isEmojiCompatReady()) {
            try {
                return EmojiCompat.get().process(emoji);
            } catch (Throwable t) {
                // 只弹一次，避免 draw() 里每个 emoji 都弹
                if (!emojiProcessErrorShown) {
                    emojiProcessErrorShown = true;
                    toast(getContext().getString(R.string.emoji_compat_process_fail, t));
                }
            }
        }
        return emoji;
    }

    // ==================== 背景颜色 ====================

    /**
     * 设置背景颜色。
     *
     * @param color ARGB 颜色值
     */
    public void setBackgroundColor(int color) {
        this.backgroundColor = color;
        invalidateSelf();
    }

    /**
     * 通过颜色资源 ID 设置背景颜色。
     *
     * @param colorRes 颜色资源 ID
     */
    public void setBackgroundColorRes(int colorRes) {
        this.backgroundColor = ContextCompat.getColor(getContext(), colorRes);
        invalidateSelf();
    }

    /**
     * @return 当前背景颜色（ARGB）
     */
    public int getBackgroundColor() {
        return backgroundColor;
    }

    // ==================== 导出为 Bitmap ====================

    /**
     * 将当前 Emoji 背景绘制为一张 Bitmap。
     *
     * <p>用于分享、导出等场景。绘制结果与屏幕显示一致（含背景色和全部 Emoji）。
     *
     * @return 当前视图尺寸的 ARGB_8888 Bitmap；若视图尚未布局（宽高为 0）则返回 null
     */
    public Bitmap toBitmap() {
        if (viewWidth <= 0 || viewHeight <= 0) {
            return null;
        }
        Bitmap bitmap = Bitmap.createBitmap(viewWidth, viewHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        // draw() 内部已包含背景色绘制，这里不再重复
        draw(canvas);
        return bitmap;
    }

    // ==================== Drawable 生命周期 ====================

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        if (bounds.width() > 0 && bounds.height() > 0) {
            viewWidth = bounds.width();
            viewHeight = bounds.height();
            // 参考 BubbleBackgroundView：maxRadius = min(w, h) / 8
            mMaxRadius = Math.min(viewWidth, viewHeight) / MAX_RADIUS_DIVISOR;
            if (mMaxRadius < mMinRadius) {
                mMaxRadius = mMinRadius;
            }
            // 预先计算网格行列数
            gridCols = Math.max(1, (int) Math.ceil(viewWidth / mGridCellSize));
            gridRows = Math.max(1, (int) Math.ceil(viewHeight / mGridCellSize));
            regenerateLayoutAsync();
        }
    }

    /**
     * 手动触发重新生成布局（例如长按刷新）。
     *
     * <p>保留当前已显示的 Emoji，异步计算新布局；算完后由 {@link #applyLayoutResult(List)} 一次性替换，避免中途出现空白。
     */
    public void refreshLayout() {
        if (viewWidth > 0 && viewHeight > 0) {
            regenerateLayoutAsync();
        }
    }

    // ==================== 布局算法 ====================

    /**
     * 重叠判定：参考 BubbleBackgroundView 的 {@code dist < r1 + r2 + padding}。
     *
     * @param a 第一个 Emoji
     * @param b 第二个 Emoji
     * @param padding 负值表示允许重叠，正值表示要求间隔
     * @return true 表示两者重叠
     */
    private static boolean isOverlap(EmojiItem a, EmojiItem b, float padding) {
        float dx = a.x - b.x;
        float dy = a.y - b.y;
        float dist = (float) Math.hypot(dx, dy);
        return dist < (a.size + b.size) + padding;
    }

    /**
     * 异步重新生成布局。
     *
     * <p>实现要点：
     *
     * <ul>
     *   <li>通过递增 {@link #layoutGeneration} 标记一次新请求；
     *   <li>只提交<b>一个</b>任务到单线程池，任务内部完成"计算 + 切主线程应用"；
     *   <li>不使用 {@code Future.get()} 阻塞等待，避免任务堆积；
     *   <li>应用结果前校验代次，旧任务的结果会被安全丢弃。
     * </ul>
     */
    private void regenerateLayoutAsync() {
        if (released) {
            return;
        }
        if (EMOJI_LIST.length == 0) {
            if (layoutCompleteListener != null) {
                mainHandler.post(() -> layoutCompleteListener.onLayoutComplete(0, 0));
            }
            return;
        }

        // 生成本次请求的代次，旧任务的回调会因代次不匹配被丢弃
        final int generation = layoutGeneration.incrementAndGet();

        // 快照当前参数，避免工作线程读取到被修改的字段
        final int w = viewWidth;
        final int h = viewHeight;
        final float minR = mMinRadius;
        final float maxR = mMaxRadius;
        final float padding = mPadding;
        final float gridCell = mGridCellSize;
        final int cols = gridCols;
        final int rows = gridRows;
        final int maxBubbles = MAX_BUBBLES;
        final int placeTries = PLACE_TRIES;

        currentLayoutTask =
                executor.submit(
                        () -> {
                            List<EmojiItem> result =
                                    computeLayout(
                                            w,
                                            h,
                                            minR,
                                            maxR,
                                            padding,
                                            gridCell,
                                            cols,
                                            rows,
                                            maxBubbles,
                                            placeTries);

                            if (Thread.currentThread().isInterrupted()) {
                                // 被中断时不再回主线程刷新（released 场景）
                                return;
                            }

                            final List<EmojiItem> finalResult = result;
                            mainHandler.post(
                                    () -> {
                                        // 双重校验：释放 / 代次过期都直接丢弃
                                        if (released) {
                                            return;
                                        }
                                        if (generation != layoutGeneration.get()) {
                                            return;
                                        }
                                        applyLayoutResult(finalResult);
                                        notifyLayoutResult(finalResult.size(), finalResult.size());
                                    });
                        });
    }

    /**
     * 真正的布局计算（在工作线程执行，不得触碰主线程状态）。
     *
     * <p>使用空间网格加速碰撞检测：把画布按 {@code gridCell} 划分，每个 Emoji 只与 周围若干单元格内的已有 Emoji 比较，把原来的 O(n²) 降到接近
     * O(n)。
     *
     * <p>复用成员变量 {@link #random}、{@link #grid}、{@link #pendingItems}， 避免每次刷新都分配新对象；由于 executor
     * 是单线程且这些字段只在计算线程访问， 因此无需额外同步。
     *
     * @return 计算得到的 Emoji 列表（可能为空）
     */
    private List<EmojiItem> computeLayout(
            int w,
            int h,
            float minR,
            float maxR,
            float padding,
            float gridCell,
            int cols,
            int rows,
            int maxBubbles,
            int placeTries) {

        // 复用容器：先清空
        grid.clear();
        pendingItems.clear();

        for (int i = 0; i < maxBubbles; i++) {
            if (Thread.currentThread().isInterrupted()) {
                break;
            }

            EmojiItem candidate = null;

            for (int tries = placeTries; tries > 0; tries--) {
                if (Thread.currentThread().isInterrupted()) {
                    return pendingItems;
                }

                // 随机中心
                float x = random.nextFloat() * w;
                float y = random.nextFloat() * h;

                // 随机半径
                float radius = minR + random.nextFloat() * (maxR - minR);

                // 参考 BubbleBackgroundView：夹紧半径，避免超出边界
                radius = Math.min(radius, Math.min(x, w - x));
                radius = Math.min(radius, Math.min(y, h - y));

                if (radius < minR) {
                    continue;
                }

                EmojiItem item = new EmojiItem();
                item.x = x;
                item.y = y;
                item.size = radius; // 这里 size 作为半径使用
                item.emoji = EMOJI_LIST[random.nextInt(EMOJI_LIST.length)];

                // 与周围单元格内的已放置项做碰撞检测
                if (!hasCollision(grid, item, padding, gridCell, cols, rows)) {
                    candidate = item;
                    break;
                }
            }

            if (candidate != null) {
                pendingItems.add(candidate);
                addToGrid(grid, candidate, gridCell, cols, rows);
            }
        }

        // 返回一份拷贝，避免把成员容器的引用交给主线程
        return new ArrayList<>(pendingItems);
    }

    /** 计算网格坐标 key（col/row 已在合法范围内）。 */
    private static long cellKey(int col, int row) {
        return ((long) col << 32) | (row & 0xffffffffL);
    }

    /** 把 emoji 加入其中心所在的单元格。 */
    private static void addToGrid(
            Map<Long, List<EmojiItem>> grid, EmojiItem item, float gridCell, int cols, int rows) {
        int col = clamp((int) (item.x / gridCell), 0, cols - 1);
        int row = clamp((int) (item.y / gridCell), 0, rows - 1);
        long key = cellKey(col, row);
        List<EmojiItem> bucket = grid.get(key);
        if (bucket == null) {
            bucket = new ArrayList<>(4);
            grid.put(key, bucket);
        }
        bucket.add(item);
    }

    /**
     * 检测候选 Emoji 是否与周围单元格内的已有 Emoji 碰撞。
     *
     * <p>由于 Emoji 半径可能超过单元格边长，这里按需要扩大检查范围。
     */
    private static boolean hasCollision(
            Map<Long, List<EmojiItem>> grid,
            EmojiItem candidate,
            float padding,
            float gridCell,
            int cols,
            int rows) {

        int col = clamp((int) (candidate.x / gridCell), 0, cols - 1);
        int row = clamp((int) (candidate.y / gridCell), 0, rows - 1);

        // 需要扫描的半径（单元格数）：至少 1，若 emoji 半径超过单元格则扩大到 ceil(r / cell)
        int reach = Math.max(1, (int) Math.ceil(candidate.size / gridCell));

        int minCol = Math.max(0, col - reach);
        int maxCol = Math.min(cols - 1, col + reach);
        int minRow = Math.max(0, row - reach);
        int maxRow = Math.min(rows - 1, row + reach);

        for (int c = minCol; c <= maxCol; c++) {
            for (int r = minRow; r <= maxRow; r++) {
                List<EmojiItem> bucket = grid.get(cellKey(c, r));
                if (bucket == null) {
                    continue;
                }
                for (EmojiItem existing : bucket) {
                    if (isOverlap(candidate, existing, padding)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 整数夹紧辅助。 */
    private static int clamp(int v, int lo, int hi) {
        if (v < lo) return lo;
        if (v > hi) return hi;
        return v;
    }

    /**
     * 通知布局完成回调（切到主线程）。
     *
     * @param total 期望总数
     * @param placed 实际放置数
     */
    private void notifyLayoutResult(int total, int placed) {
        if (layoutCompleteListener != null) {
            mainHandler.post(() -> layoutCompleteListener.onLayoutComplete(total, placed));
        }
    }

    /**
     * 将布局结果应用到当前绘制列表（主线程调用）。
     *
     * @param newItems 新的 Emoji 列表
     */
    private void applyLayoutResult(List<EmojiItem> newItems) {
        emojis.clear();
        emojis.addAll(newItems);
        invalidateSelf();
    }

    // ==================== 绘制 ====================

    @Override
    public void draw(@NonNull Canvas canvas) {
        // 先铺背景色
        canvas.drawColor(backgroundColor);

        for (EmojiItem item : emojis) {
            // 参考 BubbleBackgroundView：textSize = radius * 1.6f
            emojiPaint.setTextSize(item.size * 1.6f);
            // 参考 BubbleBackgroundView：yOffset = radius * 0.35f
            float yOffset = item.size * 0.35f;
            float drawY = item.y + yOffset;

            // 用 EmojiCompat 处理字符串
            CharSequence processed = processEmoji(item.emoji);

            // 如果处理结果是 Spanned 且包含 EmojiSpan，手动逐个绘制
            // 因为 Canvas.drawText() 不认识 EmojiSpan，直接画会空白
            if (processed instanceof Spanned) {
                Spanned spanned = (Spanned) processed;
                EmojiSpan[] spans = spanned.getSpans(0, spanned.length(), EmojiSpan.class);
                if (spans != null && spans.length > 0) {
                    // 整段宽度（用于居中）
                    float totalWidth = emojiPaint.measureText(spanned, 0, spanned.length());
                    float startX = item.x - totalWidth / 2f;

                    Paint.FontMetrics fm = emojiPaint.getFontMetrics();
                    int top = (int) (drawY + fm.top);
                    int baseline = (int) drawY;
                    int bottom = (int) (drawY + fm.bottom);

                    for (EmojiSpan span : spans) {
                        int s = spanned.getSpanStart(span);
                        int e = spanned.getSpanEnd(span);
                        // 计算该 span 前面的文本宽度，用于定位
                        float prefixWidth = emojiPaint.measureText(spanned, 0, s);
                        float spanX = startX + prefixWidth;
                        // 手动绘制 EmojiSpan
                        span.draw(canvas, spanned, s, e, spanX, top, baseline, bottom, emojiPaint);
                    }
                    continue;
                }
            }

            // 没有 EmojiSpan 或 EmojiCompat 未就绪，按普通文本绘制
            canvas.drawText(processed, 0, processed.length(), item.x, drawY, emojiPaint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        emojiPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        emojiPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    // ==================== 资源释放 ====================

    /** 释放资源：取消任务、关闭线程池、注销 EmojiCompat 回调 */
    public void release() {
        released = true;
        // 递增代次，使所有尚未返回的任务结果失效
        layoutGeneration.incrementAndGet();

        Future<?> task = currentLayoutTask;
        if (task != null && !task.isDone()) {
            task.cancel(true);
        }
        currentLayoutTask = null;

        executor.shutdownNow();
        emojis.clear();
        pendingItems.clear();
        grid.clear();

        // 注销 EmojiCompat 回调，避免内存泄漏
        if (emojiInitCallback != null) {
            try {
                EmojiCompat.get().unregisterInitCallback(emojiInitCallback);
            } catch (Throwable ignored) {
            }
            emojiInitCallback = null;
        }

        layoutCompleteListener = null;
    }

    // ==================== 数据结构 ====================

    /**
     * 单个 Emoji 项。
     *
     * <p>注意：这里的 {@code size} 表示半径（参考 BubbleBackgroundView 的 radius）， 绘制时 {@code textSize = size *
     * 1.6f}。
     */
    private static class EmojiItem {
        /** Emoji 字符 */
        String emoji;

        /** 中心 X 坐标 */
        float x;

        /** 中心 Y 坐标 */
        float y;

        /** 半径 */
        float size;
    }

    /** 布局完成回调 */
    public interface OnLayoutCompleteListener {
        /**
         * 布局完成时回调。
         *
         * @param totalImages 期望放置的总数
         * @param placedImages 实际放置的数量
         */
        void onLayoutComplete(int totalImages, int placedImages);
    }
}
