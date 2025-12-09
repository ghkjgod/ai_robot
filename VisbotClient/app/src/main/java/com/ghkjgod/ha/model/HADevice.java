package com.ghkjgod.ha.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Home Assistant 设备模型
 */
public class HADevice {
    @SerializedName("id")
    private String id;
    
    @SerializedName("name")
    private String name;
    
    @SerializedName("name_by_user")
    private String nameByUser;
    
    @SerializedName("area_id")
    private String areaId;
    
    @SerializedName("manufacturer")
    private String manufacturer;
    
    @SerializedName("model")
    private String model;
    
    @SerializedName("sw_version")
    private String swVersion;
    
    @SerializedName("hw_version")
    private String hwVersion;
    
    @SerializedName("via_device_id")
    private String viaDeviceId;
    
    @SerializedName("disabled_by")
    private String disabledBy;
    
    @SerializedName("configuration_url")
    private String configurationUrl;
    
    @SerializedName("entry_type")
    private String entryType;
    
    @SerializedName("identifiers")
    private List<List<String>> identifiers;
    
    @SerializedName("connections")
    private List<List<String>> connections;

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getNameByUser() {
        return nameByUser;
    }

    public void setNameByUser(String nameByUser) {
        this.nameByUser = nameByUser;
    }

    public String getAreaId() {
        return areaId;
    }

    public void setAreaId(String areaId) {
        this.areaId = areaId;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public void setManufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getSwVersion() {
        return swVersion;
    }

    public void setSwVersion(String swVersion) {
        this.swVersion = swVersion;
    }

    public String getHwVersion() {
        return hwVersion;
    }

    public void setHwVersion(String hwVersion) {
        this.hwVersion = hwVersion;
    }

    public String getViaDeviceId() {
        return viaDeviceId;
    }

    public void setViaDeviceId(String viaDeviceId) {
        this.viaDeviceId = viaDeviceId;
    }

    public String getDisabledBy() {
        return disabledBy;
    }

    public void setDisabledBy(String disabledBy) {
        this.disabledBy = disabledBy;
    }

    public String getConfigurationUrl() {
        return configurationUrl;
    }

    public void setConfigurationUrl(String configurationUrl) {
        this.configurationUrl = configurationUrl;
    }

    public String getEntryType() {
        return entryType;
    }

    public void setEntryType(String entryType) {
        this.entryType = entryType;
    }

    public List<List<String>> getIdentifiers() {
        return identifiers;
    }

    public void setIdentifiers(List<List<String>> identifiers) {
        this.identifiers = identifiers;
    }

    public List<List<String>> getConnections() {
        return connections;
    }

    public void setConnections(List<List<String>> connections) {
        this.connections = connections;
    }
    
    /**
     * 获取显示名称（优先使用用户自定义名称）
     */
    public String getDisplayName() {
        if (nameByUser != null && !nameByUser.isEmpty()) {
            return nameByUser;
        }
        return name != null ? name : id;
    }
    
    /**
     * 是否被禁用
     */
    public boolean isDisabled() {
        return disabledBy != null && !disabledBy.isEmpty();
    }

    @Override
    public String toString() {
        return "HADevice{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", nameByUser='" + nameByUser + '\'' +
                ", areaId='" + areaId + '\'' +
                ", manufacturer='" + manufacturer + '\'' +
                ", model='" + model + '\'' +
                '}';
    }
}

