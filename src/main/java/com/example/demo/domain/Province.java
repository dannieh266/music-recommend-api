package com.example.demo.domain;

public class Province {
    private Integer id;

    private String province;

    private Integer belongArea;


    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getProvince() {
        return province;
    }

    public void setProvince(String province) {
        this.province = province;
    }

    public Integer getBelongArea() {
        return belongArea;
    }

    public void setBelongArea(Integer belongArea) {
        this.belongArea = belongArea;
    }

    @Override
    public String toString() {
        return "province{" +
                "id=" + id +
                ", province='" + province + '\'' +
                ", belongArea=" + belongArea +
                '}';
    }

}
