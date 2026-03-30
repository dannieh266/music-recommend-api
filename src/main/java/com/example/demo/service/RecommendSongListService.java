package com.example.demo.service;

import com.example.demo.domain.Song;
import com.example.demo.domain.SongList;
import com.example.demo.recommend.dto.ProductDTO;
import com.example.demo.recommend.dto.RelateDTO;

import java.util.List;


public interface RecommendSongListService {
    /**
     * 获取评分记录
     * @return
     */
    List<RelateDTO> getRankData();

    /**
     * 获取歌单数据
     * @return
     */
    List<ProductDTO> getSongListData();

    /**
     * 根据用户评分推荐歌单
     * @param userId
     * @return
     */
    List<SongList> recommendSongListByRank(Integer userId);

    /**
     * 根据用户收藏进行歌单推荐
     * @param userId
     * @return
     */
    List<SongList> recommendSongListByCollect(Integer userId);

    /**
     * 推荐歌曲
     * @param userId
     * @return
     */
    List<Song> recommendSongs(Integer userId);

    /**
     * 获取歌曲数据
     * @return
     */
    List<ProductDTO> getSongData();

    /**
     * 获取用户收藏歌曲
     * @return
     */
    List<RelateDTO> getCollectData();

}
