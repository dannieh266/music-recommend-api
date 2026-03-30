package com.example.demo.service.impl;

import com.example.demo.dao.*;
import com.example.demo.domain.*;
import com.example.demo.recommend.core.CoreMath;
import com.example.demo.recommend.dto.ProductDTO;
import com.example.demo.recommend.dto.RelateDTO;
import com.example.demo.service.RankService;
import com.example.demo.service.RecommendSongListService;
import com.google.common.collect.Lists;
import org.apache.commons.lang3.StringUtils;
import org.checkerframework.checker.units.qual.C;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class RecommendServiceImpl implements RecommendSongListService {
    @Autowired
//    处理用户评分数据
    private RankMapper rankMapper;

    @Autowired
//    管理歌单
    private SongListMapper songListMapper;

    @Autowired
//    跟踪用户歌曲收藏
    private CollectMapper collectMapper;

    @Autowired
//    管理单个歌曲
    private SongMapper songMapper;

    @Autowired
//    管理歌曲和歌单之间的关系
    private ListSongMapper listSongMapper;

//    获取所有用户收藏的歌曲
    @Override
    public List<RelateDTO> getCollectData(){
        List<RelateDTO> relateDTOList = Lists.newArrayList();
        List<Collect> collectList = collectMapper.allCollect();
        for (Collect collect : collectList) {
            RelateDTO relateDTO = new RelateDTO();
            relateDTO.setUserId(collect.getUserId());
            relateDTO.setProductId(collect.getSongId());
//            获取听歌次数
            if (collect.getCount()!=null){
                relateDTO.setIndex(collect.getCount());
            }else{
                relateDTO.setIndex((int)(Math.random()*10+1));
            }
            //relateDTO.setIndex(1);
            relateDTOList.add(relateDTO);
        }
        if(CollectionUtils.isEmpty(relateDTOList)){
            System.out.println("--------------------List<RelateDTO>为空！");
        }
        return relateDTOList;
    }
    @Override
    public List<ProductDTO> getSongData() {
        List<ProductDTO> productDTOList = new ArrayList<>();
        List<Song> songLists = songMapper.allSong();
        for (Song song : songLists) {
            ProductDTO productDTO = new ProductDTO();
            productDTO.setProductId(song.getId());
            productDTOList.add(productDTO);
        }
        if(CollectionUtils.isEmpty(productDTOList)){
            System.out.println("----------------------List<ProductDTO>为空！");
        }
        return productDTOList;
    }
//      基于用户收藏推荐歌曲
    @Override
    public List<Song> recommendSongs(Integer userId){
        CoreMath coreMath = new CoreMath();
        List<RelateDTO> relateDTOList = getCollectData();
        //执行推荐算法（指定用户，所有的收藏数据）
        List<Integer> recommendations = coreMath.recommend(userId, relateDTOList);
        if(recommendations == null) {
            return null;
        }

        List<ProductDTO> productDTOList= getSongData().stream().filter(e->recommendations.contains(e.getProductId())).collect(Collectors.toList());
        //如果推荐id为空
        if(CollectionUtils.isEmpty(productDTOList)){
            System.out.println("-----------推荐的歌曲id集为空！");
            return songMapper.allSong();
        }
        List<Song> songList = new ArrayList<>();
        //获取歌曲id
        List<Integer> productIdList = productDTOList.stream().map(e -> e.getProductId()).collect(Collectors.toList());
        //根据歌曲id获取歌曲
        for (Integer productId : productIdList) {
            songList.add(songMapper.selectByPrimaryKey(productId));
        }
        return songList;
    }
//      获取用户评分数据（RelateDTO 格式）
    @Override
    public List<RelateDTO> getRankData() {
        List<RelateDTO> relateList = Lists.newArrayList();
        List<Rank> rankList = rankMapper.selectRanks();
        for (Rank rank : rankList) {
            RelateDTO relateDTO = new RelateDTO();
            relateDTO.setUserId(rank.getConsumerId().intValue());
            relateDTO.setProductId(rank.getSongListId().intValue());
            relateDTO.setIndex(rank.getScore());
            relateList.add(relateDTO);
        }
        if(CollectionUtils.isEmpty(relateList)){
            System.out.println("--------------------List<RelateDTO>为空！");
        }
        return relateList;
    }

//      获取所有歌单数据（ProductDTO 格式）
    @Override
    public List<ProductDTO> getSongListData() {
        List<ProductDTO> productDTOList = new ArrayList<>();
        List<SongList> songLists = songListMapper.allSongList();
        for (SongList songList : songLists) {
            ProductDTO productDTO = new ProductDTO();
            productDTO.setProductId(songList.getId());
            productDTOList.add(productDTO);
        }
        if(CollectionUtils.isEmpty(productDTOList)){
            System.out.println("----------------------List<ProductDTO>为空！");
        }
        return productDTOList;
    }

//      基于用户评分推荐歌单
    @Override
    public List<SongList> recommendSongListByRank(Integer userId){
        CoreMath coreMath = new CoreMath();
        List<RelateDTO> data = getRankData();
        //执行推荐算法
        List<Integer> recommendations = coreMath.recommend(userId, data);
        //根据返回的商品ids 从getProductData()进行过滤出 所有ProductDTO
        List<ProductDTO> productDTOS = getSongListData();
        List<ProductDTO> productDTOList= productDTOS.stream().filter(e->recommendations.contains(e.getProductId())).collect(Collectors.toList());
        //如果推荐id为空
        if(CollectionUtils.isEmpty(productDTOList)){
            System.out.println("-----------推荐的歌单id集为空！");
            return songListMapper.allSongList();
        }
        List<SongList> songList = new ArrayList<>();
        List<Integer> productIdList = productDTOList.stream().map(e -> e.getProductId()).collect(Collectors.toList());
        for (Integer productId : productIdList) {
            SongList songList1 = songListMapper.selectByPrimaryKey(productId);
            songList.add(songList1);
        }
        if(CollectionUtils.isEmpty(songList)){

            return songListMapper.allSongList();
        }
        return songList;
    }
//    根据用户收藏的歌曲，推荐包含这些歌曲的歌单。
    @Override
    public List<SongList> recommendSongListByCollect(Integer userId){
        // 1. 获取推荐歌曲
        List<Song> songs = recommendSongs(userId);

        // 2. 若为空则返回所有歌单
        if (CollectionUtils.isEmpty(songs)) {
            return songListMapper.allSongList();
        }

        // 3. 获取所有歌单-歌曲关联记录
        List<ListSong> allListSongs = listSongMapper.allListSong();

        // 4. 提取推荐歌曲ID
        List<Integer> songIds = songs.stream()
                .map(Song::getId)
                .collect(Collectors.toList());

        // 5. 找到所有包含推荐歌曲的歌单
        List<ListSong> listSongs = allListSongs.stream()
                .filter(e -> songIds.contains(e.getSongId()))
                .collect(Collectors.toList());

        // 6. 去重歌单ID(映射（转换）为其songListId字段的值,并去重(无序)
        Set<Integer> songListIds = listSongs.stream()
                .map(ListSong::getSongListId)
                .collect(Collectors.toSet());

        // 7. 查询歌单详情（过滤空值）
        List<SongList> songLists = songListIds.stream()
                .map(id -> songListMapper.selectByPrimaryKey(id))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        System.out.println("__________歌单部分[协同过滤]推荐结果:"+songListIds+"__________");
        // 8. 降级策略：返回所有歌单

//        return CollectionUtils.isEmpty(songLists) ?
//                songListMapper.allSongList() : songLists;
        // 8. 如果推荐歌单数量小于10个，随机补充不重复的歌单
        if (songLists.size() < 10) {
            int needToAdd = 10 - songLists.size();
            System.out.println("__________歌单数量不足10个，随机补充了" + needToAdd + "个歌单__________");

            // 获取所有歌单
            List<SongList> allSongLists = songListMapper.allSongList();

            // 随机打乱全部歌单顺序
            Collections.shuffle(allSongLists);

            // 创建已有歌单ID集合，用于去重
            Set<Integer> existingSongListIds = songLists.stream()
                    .map(SongList::getId)
                    .collect(Collectors.toSet());

            // 筛选出不在推荐结果中的歌单
            List<SongList> additionalSongLists = allSongLists.stream()
                    .filter(songList -> !existingSongListIds.contains(songList.getId()))
                    .limit(needToAdd)
                    .collect(Collectors.toList());

            // 添加到推荐结果中
            songLists.addAll(additionalSongLists);

//            System.out.println("__________歌单部分[补充后]推荐结果数量:" + songLists.size() + "__________");
        }

        // 9. 降级策略：返回所有歌单（如果经过补充后还是为空，这种情况几乎不可能发生）
        return CollectionUtils.isEmpty(songLists) ?
                songListMapper.allSongList() : songLists;
    }



}
