package com.example.demo.dao;

import org.springframework.stereotype.Repository;

@Repository
public interface AreaMapper {
    // 查出当前区域的distance
    String selectDistance(int id);

}
