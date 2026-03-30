package com.example.demo.service.impl;

import com.example.demo.dao.RankMapper;
import com.example.demo.dao.RankSongMapper;
import com.example.demo.domain.Rank;
import com.example.demo.domain.RankSong;
import com.example.demo.service.RankService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RankServiceImpl implements RankService {

    @Autowired
    private RankMapper rankMapper;

    @Autowired
    private RankSongMapper rankSongMapper;


    @Override
    public int rankOfSongListId(Long songListId) {
        int t = rankMapper.selectRankNum(songListId);
        if (t == 0) {
            t = 1;
        }

        return rankMapper.selectScoreSum(songListId) / t;
    }

    @Override
    public boolean addRank(Rank rank) {

        return rankMapper.insertSelective(rank) > 0 ? true:false;
    }

    // 添加歌曲评分
    @Override
    public boolean addRankSong(RankSong rankSong) {

        return rankSongMapper.insert(rankSong) > 0 ? true:false;
    }

    // 获取歌曲评分
    @Override
    public Integer rankSongScore(long songId, long consumerId) {
        Integer score = rankSongMapper.selectRankSong(songId, consumerId);
        return score;
    }

    @Override
    public boolean updateRankSong(RankSong rankSong) {
        int t = rankSongMapper.updateRankSong(rankSong);
        if(t > 0) {
            return true;
        }
        return false;
    }

    @Override
    public List<RankSong> getHistorySong(long customerId) {
        List<RankSong> historicalSong = rankSongMapper.getHistoricalSong(customerId);
        return historicalSong;
    }

    // 为了计算惩罚因子查询听歌的人数
    @Override
    public int selectCountBysongId(Long songId) {
        int count = rankSongMapper.selectCountBysongId(songId);
        return count;
    }

}
