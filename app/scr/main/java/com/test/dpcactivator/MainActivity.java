package com.test.dpcactivator;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {

    private static final String TARGET_PKG = "io.shoonya.shoonyadpc";
    private static final String TARGET_COMPONENT =
            "io.shoonya.shoonyadpc/com.shoonyaos.shoonyadpc.receivers.AdminReceiver";

    private TextView tvLog;
    private Button btnSetOwner;
    private Button btnClearOwner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvLog = findViewById(R.id.tvLog);
        btnSetOwner = findViewById(R.id.btnSetOwner);
        btnClearOwner = findViewById(R.id.btnClearOwner);

        btnSetOwner.setOnClickListener(v -> activateDeviceOwner());
        btnClearOwner.setOnClickListener(v -> confirmAndClearOwner());
    }

    private void activateDeviceOwner() {
        setButtonsEnabled(false);
        appendLog("\n>>> 开始执行 dpm set-device-owner ...");

        new Thread(() -> {
            String cmdSet = "dpm set-device-owner " + TARGET_COMPONENT;
            CmdResult res = runRootCommand(cmdSet);

            runOnUiThread(() -> appendLog("退出码: " + res.exitCode + "\n输出: " + res.output));

            if (res.exitCode == 0 && res.output.contains("Success")) {
                runOnUiThread(() -> appendLog(">>> 激活成功，正在启动 " + TARGET_PKG + " ..."));
                String cmdLaunch = "monkey -p " + TARGET_PKG + " -c android.intent.category.LAUNCHER 1";
                CmdResult launchRes = runRootCommand(cmdLaunch);
                runOnUiThread(() -> {
                    appendLog("启动结果: " + launchRes.output);
                    setButtonsEnabled(true);
                });
            } else {
                runOnUiThread(() -> {
                    appendLog(">>> 激活失败，请检查：1.是否已授权Root 2.是否已安装目标APK 3.是否存在已登录账号");
                    setButtonsEnabled(true);
                });
            }
        }).start();
    }

    private void confirmAndClearOwner() {
        new AlertDialog.Builder(this)
                .setTitle("确认解除锁定")
                .setMessage("将清除 Device Owner 系统记录并立即重启设备，是否继续？")
                .setPositiveButton("确认并重启", (dialog, which) -> clearDeviceOwnerAndReboot())
                .setNegativeButton("取消", null)
                .show();
    }

    private void clearDeviceOwnerAndReboot() {
        setButtonsEnabled(false);
        appendLog("\n>>> 正在清除 Device Owner 记录并重启...");

        new Thread(() -> {
            String cmd = "rm -f /data/system/device_owner.xml /data/system/device_owner_2.xml "
                    + "/data/system/users/0/device_owner.xml /data/system/users/0/device_owner_2.xml "
                    + "&& sync && reboot";
            CmdResult res = runRootCommand(cmd);
            runOnUiThread(() -> {
                appendLog("执行结果: " + res.output);
                setButtonsEnabled(true);
            });
        }).start();
    }

    private CmdResult runRootCommand(String command) {
        StringBuilder output = new StringBuilder();
        int exitCode = -1;
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
            BufferedReader stdOut = new BufferedReader(new InputStreamReader(process.getInputStream()));
            BufferedReader stdErr = new BufferedReader(new InputStreamReader(process.getErrorStream()));

            String line;
            while ((line = stdOut.readLine()) != null) {
                output.append(line).append("\n");
            }
            while ((line = stdErr.readLine()) != null) {
                output.append("[ERR] ").append(line).append("\n");
            }
            exitCode = process.waitFor();
        } catch (Exception e) {
            output.append("[EXCEPTION] ").append(e.getMessage());
        }
        return new CmdResult(exitCode, output.toString().trim());
    }

    private void appendLog(String msg) {
        tvLog.append("\n" + msg);
    }

    private void setButtonsEnabled(boolean enabled) {
        btnSetOwner.setEnabled(enabled);
        btnClearOwner.setEnabled(enabled);
    }

    private static class CmdResult {
        final int exitCode;
        final String output;

        CmdResult(int exitCode, String output) {
            this.exitCode = exitCode;
            this.output = output.isEmpty() ? "(无输出)" : output;
        }
    }
}
