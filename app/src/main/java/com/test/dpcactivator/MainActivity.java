package com.test.dpcactivator;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final String DPC_COMPONENT =
            "io.shoonya.shoonyadpc/com.shoonyaos.shoonyadpc.receivers.AdminReceiver";

    private Button btnSetOwner;
    private Button btnClearOwner;
    private TextView tvLog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        btnSetOwner = findViewById(R.id.btnSetOwner);
        btnClearOwner = findViewById(R.id.btnClearOwner);
        tvLog = findViewById(R.id.tvLog);

        btnSetOwner.setOnClickListener(v -> runRootCommand(
                "激活 Device Owner",
                "dpm set-device-owner " + DPC_COMPONENT
        ));

        btnClearOwner.setOnClickListener(v -> runRootCommand(
                "返修解除锁定并重启",
                "dpm remove-active-admin " + DPC_COMPONENT + "; reboot"
        ));
    }

    private void runRootCommand(String actionName, String shellCmd) {
        setButtonsEnabled(false);
        appendLog("\n>>> 开始执行 [" + actionName + "] ...\n命令: " + shellCmd);

        new Thread(() -> {
            StringBuilder outSb = new StringBuilder();
            StringBuilder errSb = new StringBuilder();
            int exitCode = -1;

            try {
                Process process = Runtime.getRuntime().exec("su");
                DataOutputStream os = new DataOutputStream(process.getOutputStream());

                os.write((shellCmd + "\n").getBytes(StandardCharsets.UTF_8));
                os.write("exit\n".getBytes(StandardCharsets.UTF_8));
                os.flush();
                os.close();

                BufferedReader stdOut = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
                BufferedReader stdErr = new BufferedReader(
                        new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8));

                String line;
                while ((line = stdOut.readLine()) != null) {
                    outSb.append(line).append("\n");
                }
                while ((line = stdErr.readLine()) != null) {
                    errSb.append(line).append("\n");
                }

                exitCode = process.waitFor();
                stdOut.close();
                stdErr.close();
            } catch (Exception e) {
                errSb.append("执行异常: ").append(e.getMessage()).append("\n");
            }

            final int finalCode = exitCode;
            final String outText = outSb.toString().trim();
            final String errText = errSb.toString().trim();

            runOnUiThread(() -> {
                appendLog("退出码: " + finalCode);
                if (!outText.isEmpty()) {
                    appendLog("标准输出:\n" + outText);
                }
                if (!errText.isEmpty()) {
                    appendLog("错误输出:\n" + errText);
                }
                if (finalCode == 0 && errText.isEmpty()) {
                    appendLog(">>> 操作完成");
                } else {
                    appendLog(">>> 操作未完全成功，请核对上方输出");
                }
                setButtonsEnabled(true);
            });
        }).start();
    }

    private void setButtonsEnabled(boolean enabled) {
        btnSetOwner.setEnabled(enabled);
        btnClearOwner.setEnabled(enabled);
    }

    private void appendLog(String text) {
        tvLog.append("\n" + text);
    }
}
