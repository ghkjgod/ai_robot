package com.example.visbotclient.adapter;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.visbotclient.R;
import com.example.visbotclient.model.DeviceItem;
import com.ghkjgod.ha.model.HaEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * 设备列表适配器
 */
public class DeviceAdapter extends RecyclerView.Adapter<DeviceAdapter.DeviceViewHolder> {

    private List<DeviceItem> deviceItems = new ArrayList<>();
    private OnDeviceControlListener controlListener;

    public interface OnDeviceControlListener {
        void onTurnOn(String entityId);
        void onTurnOff(String entityId);
        void onToggle(String entityId);
        void onSetBrightness(String entityId, int brightness);
        void onSetTemperature(String entityId, float temperature);
        void onSetFanSpeed(String entityId, String speed);
        void onSetHvacMode(String entityId, String mode);
    }

    public DeviceAdapter(OnDeviceControlListener listener) {
        this.controlListener = listener;
    }

    public void setDevices(List<DeviceItem> devices) {
        this.deviceItems = devices;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DeviceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_device, parent, false);
        return new DeviceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DeviceViewHolder holder, int position) {
        DeviceItem item = deviceItems.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return deviceItems.size();
    }

    class DeviceViewHolder extends RecyclerView.ViewHolder {
        TextView tvDeviceIcon;
        TextView tvDeviceName;
        TextView tvDeviceInfo;
        View viewStatusIndicator;
        LinearLayout llEntities;
        LinearLayout llEntityContainer;

        DeviceViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDeviceIcon = itemView.findViewById(R.id.tv_device_icon);
            tvDeviceName = itemView.findViewById(R.id.tv_device_name);
            tvDeviceInfo = itemView.findViewById(R.id.tv_device_info);
            viewStatusIndicator = itemView.findViewById(R.id.view_status_indicator);
            llEntities = itemView.findViewById(R.id.ll_entities);
            llEntityContainer = itemView.findViewById(R.id.ll_entity_container);
        }

        void bind(DeviceItem item) {
            // 设置设备基本信息
            tvDeviceIcon.setText(item.getIcon());
            tvDeviceName.setText(item.getDevice().getDisplayName());
            tvDeviceInfo.setText(item.getAreaName() + " • " + item.getPrimaryType());

            // 设置状态指示器
            if (item.isAvailable()) {
                String state = item.getMainState();
                if ("on".equals(state)) {
                    viewStatusIndicator.setBackgroundColor(Color.parseColor("#4CAF50")); // 绿色
                } else if ("off".equals(state)) {
                    viewStatusIndicator.setBackgroundColor(Color.parseColor("#9E9E9E")); // 灰色
                } else {
                    viewStatusIndicator.setBackgroundColor(Color.parseColor("#2196F3")); // 蓝色
                }
            } else {
                viewStatusIndicator.setBackgroundColor(Color.parseColor("#F44336")); // 红色
            }

            // 点击展开/收起
            itemView.setOnClickListener(v -> {
                item.toggleExpanded();
                if (item.isExpanded()) {
                    showEntityControls(item);
                    llEntities.setVisibility(View.VISIBLE);
                } else {
                    llEntities.setVisibility(View.GONE);
                }
            });

            // 如果已展开，显示控制界面
            if (item.isExpanded()) {
                showEntityControls(item);
                llEntities.setVisibility(View.VISIBLE);
            } else {
                llEntities.setVisibility(View.GONE);
            }
        }

        private void showEntityControls(DeviceItem item) {
            llEntityContainer.removeAllViews();

            for (HaEntity entity : item.getEntities()) {
                View entityView = createEntityControlView(entity);
                if (entityView != null) {
                    llEntityContainer.addView(entityView);
                }
            }
        }

        private View createEntityControlView(HaEntity entity) {
            LayoutInflater inflater = LayoutInflater.from(itemView.getContext());
            View view = inflater.inflate(R.layout.item_entity_control, llEntityContainer, false);

            TextView tvEntityName = view.findViewById(R.id.tv_entity_name);
            TextView tvEntityState = view.findViewById(R.id.tv_entity_state);
            LinearLayout llControls = view.findViewById(R.id.ll_controls);

            tvEntityName.setText(entity.getFriendlyName());
            tvEntityState.setText(entity.getState());

            // 根据实体类型添加控制按钮
            String domain = entity.getDomain();
            switch (domain) {
                case "light":
                    addLightControls(llControls, entity);
                    break;
                case "fan":
                    addFanControls(llControls, entity);
                    break;
                case "climate":
                    addClimateControls(llControls, entity);
                    break;
                case "switch":
                case "cover":
                    addSwitchControls(llControls, entity);
                    break;
                default:
                    // 传感器等只读实体不添加控制按钮
                    break;
            }

            return view;
        }

        private void addLightControls(LinearLayout container, HaEntity entity) {
            LayoutInflater inflater = LayoutInflater.from(container.getContext());

            // 开关按钮
            LinearLayout btnLayout = new LinearLayout(container.getContext());
            btnLayout.setOrientation(LinearLayout.HORIZONTAL);
            btnLayout.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            Button btnOn = createButton("开灯", v -> controlListener.onTurnOn(entity.getEntityId()));
            Button btnOff = createButton("关灯", v -> controlListener.onTurnOff(entity.getEntityId()));
            Button btnToggle = createButton("切换", v -> controlListener.onToggle(entity.getEntityId()));

            btnLayout.addView(btnOn);
            btnLayout.addView(btnOff);
            btnLayout.addView(btnToggle);
            container.addView(btnLayout);

            // 亮度控制
            TextView tvBrightness = new TextView(container.getContext());
            tvBrightness.setText("亮度控制");
            tvBrightness.setTextSize(12);
            tvBrightness.setPadding(0, 16, 0, 8);
            container.addView(tvBrightness);

            SeekBar seekBar = new SeekBar(container.getContext());
            seekBar.setMax(255);
            seekBar.setProgress(128);
            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {}

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    controlListener.onSetBrightness(entity.getEntityId(), seekBar.getProgress());
                }
            });
            container.addView(seekBar);
        }

        private void addFanControls(LinearLayout container, HaEntity entity) {
            // 开关按钮
            LinearLayout btnLayout = new LinearLayout(container.getContext());
            btnLayout.setOrientation(LinearLayout.HORIZONTAL);

            Button btnOn = createButton("开启", v -> controlListener.onTurnOn(entity.getEntityId()));
            Button btnOff = createButton("关闭", v -> controlListener.onTurnOff(entity.getEntityId()));

            btnLayout.addView(btnOn);
            btnLayout.addView(btnOff);
            container.addView(btnLayout);

            // 风速控制
            TextView tvSpeed = new TextView(container.getContext());
            tvSpeed.setText("风速控制");
            tvSpeed.setTextSize(12);
            tvSpeed.setPadding(0, 16, 0, 8);
            container.addView(tvSpeed);

            LinearLayout speedLayout = new LinearLayout(container.getContext());
            speedLayout.setOrientation(LinearLayout.HORIZONTAL);

            String[] speeds = {"低速", "中速", "高速"};
            String[] speedValues = {"low", "medium", "high"};
            for (int i = 0; i < speeds.length; i++) {
                final String speedValue = speedValues[i];
                Button btnSpeed = createButton(speeds[i], 
                    v -> controlListener.onSetFanSpeed(entity.getEntityId(), speedValue));
                speedLayout.addView(btnSpeed);
            }
            container.addView(speedLayout);
        }

        private void addClimateControls(LinearLayout container, HaEntity entity) {
            // 开关按钮
            LinearLayout btnLayout = new LinearLayout(container.getContext());
            btnLayout.setOrientation(LinearLayout.HORIZONTAL);

            Button btnOn = createButton("开启", v -> controlListener.onTurnOn(entity.getEntityId()));
            Button btnOff = createButton("关闭", v -> controlListener.onTurnOff(entity.getEntityId()));

            btnLayout.addView(btnOn);
            btnLayout.addView(btnOff);
            container.addView(btnLayout);

            // 模式控制
            TextView tvMode = new TextView(container.getContext());
            tvMode.setText("模式控制");
            tvMode.setTextSize(12);
            tvMode.setPadding(0, 16, 0, 8);
            container.addView(tvMode);

            LinearLayout modeLayout = new LinearLayout(container.getContext());
            modeLayout.setOrientation(LinearLayout.HORIZONTAL);

            String[] modes = {"制冷", "制热", "除湿", "送风"};
            String[] modeValues = {"cool", "heat", "dry", "fan_only"};
            for (int i = 0; i < modes.length; i++) {
                final String modeValue = modeValues[i];
                Button btnMode = createButton(modes[i], 
                    v -> controlListener.onSetHvacMode(entity.getEntityId(), modeValue));
                modeLayout.addView(btnMode);
            }
            container.addView(modeLayout);

            // 温度控制
            TextView tvTemp = new TextView(container.getContext());
            tvTemp.setText("温度控制 (16-30°C)");
            tvTemp.setTextSize(12);
            tvTemp.setPadding(0, 16, 0, 8);
            container.addView(tvTemp);

            SeekBar seekBar = new SeekBar(container.getContext());
            seekBar.setMax(14); // 16-30度，共14个刻度
            seekBar.setProgress(8); // 默认24度
            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    tvTemp.setText("温度控制: " + (16 + progress) + "°C");
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    float temp = 16 + seekBar.getProgress();
                    controlListener.onSetTemperature(entity.getEntityId(), temp);
                }
            });
            container.addView(seekBar);
        }

        private void addSwitchControls(LinearLayout container, HaEntity entity) {
            LinearLayout btnLayout = new LinearLayout(container.getContext());
            btnLayout.setOrientation(LinearLayout.HORIZONTAL);

            Button btnOn = createButton("打开", v -> controlListener.onTurnOn(entity.getEntityId()));
            Button btnOff = createButton("关闭", v -> controlListener.onTurnOff(entity.getEntityId()));
            Button btnToggle = createButton("切换", v -> controlListener.onToggle(entity.getEntityId()));

            btnLayout.addView(btnOn);
            btnLayout.addView(btnOff);
            btnLayout.addView(btnToggle);
            container.addView(btnLayout);
        }

        private Button createButton(String text, View.OnClickListener listener) {
            Button button = new Button(itemView.getContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1.0f);
            params.setMargins(4, 4, 4, 4);
            button.setLayoutParams(params);
            button.setText(text);
            button.setTextSize(12);
            button.setOnClickListener(listener);
            return button;
        }
    }
}

