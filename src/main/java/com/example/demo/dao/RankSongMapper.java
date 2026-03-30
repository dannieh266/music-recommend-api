package com.example.demo.dao;

import com.example.demo.domain.Rank;
import com.example.demo.domain.RankSong;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RankSongMapper {
    /**
     * 插入用户-歌曲评分记录
     * @param rankSong
     * @return
     */
    int insert(RankSong rankSong);

    /**
     * 插入评分记录（不为空）
     * @param record
     * @return
     */
    int insertSelective(Rank record);

    /**
     * 查总分
     * @param songListId
     * @return
     */
    int selectScoreSum(Long songListId);

    /**
     * 查用户对歌曲的评分
     * @param songId, consumerId
     * @return
     */
    Integer selectRankSong(@Param("songId")long songId, @Param("consumerId") long consumerId);

    /**
     * 修改歌曲评分
     */
    int updateRankSong(RankSong rankSong);

    // 获取用户之前的历史评分
    List<RankSong> getHistoricalSong(long customerId);

    // 为了计算惩罚因子查询听歌的人数
    int selectCountBysongId(Long songId);

}
