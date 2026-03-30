package com.example.demo.dao;

import org.springframework.stereotype.Repository;

@Repository
public interface ProvinceMapper {
    //根据省份查询所属区域
    Integer selectArea(String location);
}
