package com.myzxapp.emoji;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.myzxapp.emoji.databinding.ActivityCrashReportBinding;

/** 崩溃报告页面：展示未捕获异常的堆栈信息 */
public class CrashReportActivity extends AppCompatActivity {

    private ActivityCrashReportBinding binding;
    private String crashInfo;
    private Intent shareIntent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCrashReportBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());WindowInsetsUtils.setupImmersiveWithIme(this, binding.getRoot());
        crashInfo = getIntent().getStringExtra("crash_info");
        binding.tvCrashInfo.setText(crashInfo);
        binding.tvCrashInfo.setTextIsSelectable(true);
        binding.start.setOnClickListener(
                v -> {
                    shareCrashInfo();
                });
        binding.backButton.setOnClickListener(
                v -> {
                    moveTaskToBack(true);
                });
    }

    private void shareCrashInfo() {
        shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, crashInfo);
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_crash_report)));
    }
}
