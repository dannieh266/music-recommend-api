package com.example.demo.recommend.core;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.StrUtil;
import com.example.demo.recommend.dto.RelateDTO;
import com.google.common.collect.Lists;


import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class CoreMath {
    /**
     * 根据目标用户的最近邻用户行为生成推荐列表
     *
     * @param userId 用户id
     * @param list   包含所有用户行为数据的列表（RelateDTO 对象列表）
     * @return
     */
    public List<Integer> recommend(Integer userId, List<RelateDTO> list) {
        Map<Double, Integer> distances = computeNearestNeighbor(userId, list);
        if (CollectionUtil.isEmpty(distances)) {
            return null;
        }

        // 直接获取最后一个 Entry，即获取最相似用户
        Map.Entry<Double, Integer> nearestEntry = ((TreeMap<Double, Integer>) distances).lastEntry();
        if (nearestEntry == null) {
//            System.out.println("[警告]歌单部分：无最相似用户");
            return null;
        }
        Integer nearest = nearestEntry.getValue();
//        数据分组处理
        Map<Integer, List<RelateDTO>> userMap = list.stream()
                .collect(Collectors.groupingBy(RelateDTO::getUserId));

        // 空指针防护
        List<RelateDTO> neighborData = userMap.get(nearest); //最相似用户信息
        List<RelateDTO> targetUserData = userMap.get(userId);//目标用户信息
        if (neighborData == null || targetUserData == null) {
            return null;
        }
//        最相似用户信息,目标用户信息
        List<Integer> neighborItemList = neighborData.stream()
                .map(RelateDTO::getProductId)
                .collect(Collectors.toList());
        Set<Integer> userItemSet = targetUserData.stream()
                .map(RelateDTO::getProductId)
                .collect(Collectors.toSet());
//        生成推荐列表（去掉目标用户已收藏的歌曲）
        List<Integer> recommendList = new ArrayList<>();
        for (Integer item : neighborItemList) {
            if (!userItemSet.contains(item)) {
                recommendList.add(item);
            }
        }
        Collections.sort(recommendList);//结果排序
        return recommendList;
    }

//    记录每个用户与目标用户的相似度,并返回
    private Map<Double, Integer> computeNearestNeighbor(Integer userId, List<RelateDTO> list) {
//        将歌曲数据（歌曲信息、听歌次数...）按userId分组
        Map<Integer, List<RelateDTO>> userMap = list.stream()
                .collect(Collectors.groupingBy(RelateDTO::getUserId));
        Map<Double, Integer> distances = new TreeMap<>();
//        相似度计算
        userMap.forEach((k, v) -> {
            if (!k.equals(userId)) {
                List<RelateDTO> targetUserData = userMap.get(userId);
                if (targetUserData != null) {
                    double distance = pearson_dis(v, targetUserData);
                    // 过滤 NaN 和 0.0
                    if (!Double.isNaN(distance) && distance != 0.0) {
                        distances.put(distance, k);
                    }
                }
            }
        });
        return distances;
    }

    /**
     * 计算两个序列间的相关系数
     *
     * @param xList 其他用户的数据集
     * @param yList 当前用户的数据集
     * @return
     */
    private double pearson_dis(List<RelateDTO> xList, List<RelateDTO> yList) {
        // 1. 初始化存储共同收藏歌曲的列表
        List<Integer> xs = new ArrayList<>();
        List<Integer> ys = new ArrayList<>();

        // 2. 将 yList 转换为 Map<ProductId, Index> 以提高查找效率
        Map<Integer, Integer> yProductIndexMap = yList.stream()
                .collect(Collectors.toMap(
                        RelateDTO::getProductId,
                        RelateDTO::getIndex,
                        (existing, replacement) -> existing
                ));

        // 3. 遍历 xList，查找共同歌曲的听歌次数
        for (RelateDTO x : xList) {
            Integer productId = x.getProductId();
            Integer yIndex = yProductIndexMap.get(productId);
//            拿到对应听歌次数
            if (yIndex != null) {
                xs.add(x.getIndex());
                ys.add(yIndex);
            }
        }

        if (xs.size() < 2) {
            System.out.println("0相关，跳过: 共同歌曲少于2个，无法可靠计算相关系数！");
            return 0.0; // 共同项太少，直接返回0表示无相似度
        }else{
            // 4. 检查共同项数量
            System.out.println("[协同过滤]发现与目标收藏高重复度用户，共同歌曲数: " + xs.size());
            // 5. 打印详细信息用于调试
            System.out.println("用户1听歌次数列表: " + xs);
            System.out.println("用户2听歌次数列表: " + ys);
        }



        // 6. 调用相关系数计算方法并处理返回值
        double result = getRelate(xs, ys);
        System.out.println("计算得到的皮尔逊系数: " + result);

        // 7. 处理NaN和极端值
        if (Double.isNaN(result)) {
            System.out.println("警告: 计算结果为NaN，可能是因为标准差为0");
            return 0.0; // 对NaN进行特殊处理
        }

        return result;
    }

    public static Double getRelate(List<Integer> xs, List<Integer> ys) {
        // 1. 输入校验
        if (xs == null || ys == null) {
            throw new IllegalArgumentException("输入列表不能为null");
        }
        if (xs.size() != ys.size()) {
            throw new IllegalArgumentException("输入列表长度必须相同");
        }
        int n = xs.size();
        if (n < 2) { // 明确要求至少2个数据点
            System.out.println("警告: 数据点少于2个，无法计算相关系数");
            return 0.0; // 更改为0.0而非NaN，统一处理方式
        }

        // 2. 计算基础统计量
        double sumX = 0.0, sumY = 0.0;
        double sumXSquared = 0.0, sumYSquared = 0.0;
        double sumXY = 0.0;

        for (int i = 0; i < n; i++) {
            int x = xs.get(i);
            int y = ys.get(i);

            sumX += x;
            sumY += y;
            sumXSquared += x * x;
            sumYSquared += y * y;
            sumXY += x * y;
        }

        // 3. 打印中间计算值用于调试
        double meanX = sumX / n;
        double meanY = sumY / n;

        // 4. 计算分子和分母
        double numerator = sumXY - (sumX * sumY) / n;
        double varianceX = sumXSquared - (sumX * sumX) / n;
        double varianceY = sumYSquared - (sumY * sumY) / n;

        // 5. 检查方差是否为零或接近零
        if (Math.abs(varianceX) < 1e-10 || Math.abs(varianceY) < 1e-10) {
            System.out.println("警告: 方差接近于0，无法计算相关系数");
            return 0.0;
        }

        double denominator = Math.sqrt(varianceX * varianceY);
        if (denominator == 0) {
            System.out.println("警告: 分母为0，无法计算相关系数");
            return 0.0;
        }

        // 6. 计算最终结果并处理精度问题
        double correlation = numerator / denominator;
        // 处理浮点数精度问题
        return Math.round(correlation * 1e12) / 1e12;
    }
}
