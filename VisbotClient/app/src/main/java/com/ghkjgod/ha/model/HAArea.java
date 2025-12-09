package com.ghkjgod.ha.model;

/**
 * Home Assistant 区域（房间/位置）模型
 */
public class HAArea {
    private String areaId;
    private String name;
    private String picture;

    public HAArea() {
    }

    public HAArea(String areaId, String name, String picture) {
        this.areaId = areaId;
        this.name = name;
        this.picture = picture;
    }

    public String getAreaId() {
        return areaId;
    }

    public void setAreaId(String areaId) {
        this.areaId = areaId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPicture() {
        return picture;
    }

    public void setPicture(String picture) {
        this.picture = picture;
    }

    @Override
    public String toString() {
        return "HAArea{" +
                "areaId='" + areaId + '\'' +
                ", name='" + name + '\'' +
                ", picture='" + picture + '\'' +
                '}';
    }
}

