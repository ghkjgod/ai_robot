package com.example.visbotclient;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 设置Activity - 桌面程序设置界面
 * 提供列表式功能清单
 */
public class SettingActivity extends AppCompatActivity {
    private static final String TAG = "SettingActivity";

    // SharedPreferences 配置
    public static final String PREFS_NAME = "ha_settings";
    public static final String KEY_SERVER_URL = "server_url";
    public static final String KEY_ACCESS_TOKEN = "access_token";

    private ListView listView;
    private TextView tvBack;
    private SharedPreferences sharedPreferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 设置全屏模式
        hideSystemUI();

        setContentView(R.layout.activity_setting);

        Log.i(TAG, "SettingActivity 已启动");

        // 初始化 SharedPreferences
        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        // 初始化UI
        initViews();

        // 设置列表项
        setupListView();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUI();
        }
    }

    /**
     * 隐藏系统UI（状态栏和导航栏）
     */
    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN);
    }

    /**
     * 初始化视图
     */
    private void initViews() {
        listView = findViewById(R.id.lv_settings);
        tvBack = findViewById(R.id.tv_back);

        // 设置返回按钮点击事件
        tvBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    /**
     * 设置列表视图
     */
    private void setupListView() {
        String[] settingItems = {
            "配置 Home Assistant",
            "Home Assistant 测试",
            "学习直播",
            "系统设置",
            "更多应用"
        };

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            this,
            android.R.layout.simple_list_item_1,
            settingItems
        );

        listView.setAdapter(adapter);

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                switch (position) {
                    case 0:
                        // 配置 Home Assistant
                        showHomeAssistantConfig();
                        break;
                    case 1:
                        // Home Assistant 测试
                        openHAActivity();
                        break;
                    case 2:
                        // 学习直播
                        openLiveActivity();
                        break;
                    case 3:
                        // 系统设置
                        openSystemSettings();
                        break;
                    case 4:
                        // 更多应用
                        showMoreApps();
                        break;
                }
            }
        });
    }

    /**
     * 显示 Home Assistant 配置对话框
     */
    private void showHomeAssistantConfig() {
        Log.i(TAG, "显示 Home Assistant 配置");

        // 创建一个简单的对话框来配置 Home Assistant
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_ha_config, null);

        android.widget.EditText etServerUrl = dialogView.findViewById(R.id.et_server_url);
        android.widget.EditText etAccessToken = dialogView.findViewById(R.id.et_access_token);

        // 加载已保存的配置
        String serverUrl = sharedPreferences.getString(KEY_SERVER_URL, "");
        String accessToken = sharedPreferences.getString(KEY_ACCESS_TOKEN, "");
        etServerUrl.setText(serverUrl);
        etAccessToken.setText(accessToken);

        new AlertDialog.Builder(this)
            .setTitle("配置 Home Assistant")
            .setView(dialogView)
            .setPositiveButton("保存", (dialog, which) -> {
                String newServerUrl = etServerUrl.getText().toString().trim();
                String newAccessToken = etAccessToken.getText().toString().trim();

                if (newServerUrl.isEmpty() || newAccessToken.isEmpty()) {
                    Toast.makeText(this, "请填写完整信息", Toast.LENGTH_SHORT).show();
                    return;
                }

                // 保存配置
                SharedPreferences.Editor editor = sharedPreferences.edit();
                editor.putString(KEY_SERVER_URL, newServerUrl);
                editor.putString(KEY_ACCESS_TOKEN, newAccessToken);
                editor.apply();

                Toast.makeText(this, "配置已保存", Toast.LENGTH_SHORT).show();
                Log.i(TAG, "Home Assistant 配置已保存");
            })
            .setNegativeButton("取消", null)
            .show();
    }

    /**
     * 打开 Home Assistant 测试工具
     */
    private void openHAActivity() {
        Log.i(TAG, "打开 Home Assistant 测试工具");
        try {
            Intent intent = new Intent(this, HAActivity.class);
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "打开 HAActivity 失败", e);
            Toast.makeText(this, "无法打开测试工具", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 打开学习直播
     */
    private void openLiveActivity() {
        Log.i(TAG, "打开学习直播");
        try {
            Intent intent = new Intent(this, LiveActivity.class);
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "打开 LiveActivity 失败", e);
            Toast.makeText(this, "无法打开学习直播", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 打开系统设置
     */
    private void openSystemSettings() {
        Log.i(TAG, "打开系统设置");
        try {
            Intent intent = new Intent(Settings.ACTION_SETTINGS);
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "打开系统设置失败", e);
            Toast.makeText(this, "无法打开系统设置", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 显示更多应用 - 显示系统已安装的应用列表
     */
    private void showMoreApps() {
        Log.i(TAG, "显示更多应用");

        // 获取已安装的应用列表
        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolveInfos = pm.queryIntentActivities(mainIntent, 0);

        // 创建应用信息列表
        List<AppInfo> appInfoList = new ArrayList<>();
        for (ResolveInfo resolveInfo : resolveInfos) {
            AppInfo appInfo = new AppInfo();
            appInfo.label = resolveInfo.loadLabel(pm).toString();
            appInfo.packageName = resolveInfo.activityInfo.packageName;
            appInfo.className = resolveInfo.activityInfo.name;
            appInfo.icon = resolveInfo.loadIcon(pm);
            appInfoList.add(appInfo);
        }

        // 按应用名称排序
        Collections.sort(appInfoList, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo o1, AppInfo o2) {
                return o1.label.compareToIgnoreCase(o2.label);
            }
        });

        Log.i(TAG, "找到 " + appInfoList.size() + " 个已安装应用");

        // 创建对话框显示应用列表
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_app_list, null);
        ListView lvApps = dialogView.findViewById(R.id.lv_apps);

        AppListAdapter adapter = new AppListAdapter(appInfoList);
        lvApps.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("更多应用")
            .setView(dialogView)
            .setNegativeButton("关闭", null)
            .create();

        lvApps.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                AppInfo appInfo = appInfoList.get(position);
                launchApp(appInfo);
                dialog.dismiss();
            }
        });

        dialog.show();
    }

    /**
     * 启动应用
     */
    private void launchApp(AppInfo appInfo) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setClassName(appInfo.packageName, appInfo.className);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            Log.i(TAG, "启动应用: " + appInfo.label);
        } catch (Exception e) {
            Log.e(TAG, "启动应用失败: " + appInfo.label, e);
            Toast.makeText(this, "无法启动应用: " + appInfo.label, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 应用信息类
     */
    private static class AppInfo {
        String label;
        String packageName;
        String className;
        Drawable icon;
    }

    /**
     * 应用列表适配器
     */
    private class AppListAdapter extends BaseAdapter {
        private List<AppInfo> appInfoList;

        public AppListAdapter(List<AppInfo> appInfoList) {
            this.appInfoList = appInfoList;
        }

        @Override
        public int getCount() {
            return appInfoList.size();
        }

        @Override
        public Object getItem(int position) {
            return appInfoList.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder holder;
            if (convertView == null) {
                convertView = LayoutInflater.from(SettingActivity.this)
                    .inflate(R.layout.item_app, parent, false);
                holder = new ViewHolder();
                holder.ivIcon = convertView.findViewById(R.id.iv_app_icon);
                holder.tvLabel = convertView.findViewById(R.id.tv_app_label);
                holder.tvPackage = convertView.findViewById(R.id.tv_app_package);
                convertView.setTag(holder);
            } else {
                holder = (ViewHolder) convertView.getTag();
            }

            AppInfo appInfo = appInfoList.get(position);
            holder.ivIcon.setImageDrawable(appInfo.icon);
            holder.tvLabel.setText(appInfo.label);
            holder.tvPackage.setText(appInfo.packageName);

            return convertView;
        }

        class ViewHolder {
            ImageView ivIcon;
            TextView tvLabel;
            TextView tvPackage;
        }
    }
    
    /**
     * 获取保存的服务器地址
     */
    public static String getServerUrl(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_SERVER_URL, "");
    }
    
    /**
     * 获取保存的访问令牌
     */
    public static String getAccessToken(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_ACCESS_TOKEN, "");
    }
}

