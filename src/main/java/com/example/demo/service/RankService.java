package com.example.demo.service;

import com.example.demo.domain.Rank;
import com.example.demo.domain.RankSong;

import java.util.List;

public interface RankService {

    int rankOfSongListId(Long songListId);

    boolean addRank(Rank rank);

    //添加歌曲评分
    boolean addRankSong(RankSong rankSong);

    // 获取歌曲评分
    Integer rankSongScore(long songId, long consumerId);

    // 修改歌曲评分
    boolean updateRankSong(RankSong rankSong);

    // 查询历史记录
    List<RankSong> getHistorySong(long customerId);

    // 为了计算惩罚因子查询听歌的人数
    int selectCountBysongId(Long songId);
}
