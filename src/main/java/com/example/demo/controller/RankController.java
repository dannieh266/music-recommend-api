package com.example.demo.controller;

import com.alibaba.fastjson.JSONObject;
import com.example.demo.domain.Rank;
import com.example.demo.domain.RankSong;
import com.example.demo.service.impl.RankServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.Random;

@RestController
@Controller
public class RankController {

    @Autowired
    private RankServiceImpl rankService;


    // 往数据库批量插入数据
    @ResponseBody
    @RequestMapping(value = "/rank/test", method = RequestMethod.GET)
    public void test() {
        long consumerId = 1;
        long songId = 31;
        int score = 1;

        RankSong rankSong = new RankSong();
        for(int j = 1; j < 7; j ++) {
            consumerId = j;
            songId = 40;
            for (int i = 0; i < 10; i++) {
                songId ++;
                Random random = new Random();
                score = random.nextInt(10) + 1;
                rankSong.setConsumerId(consumerId);
                rankSong.setSongId(songId);
                rankSong.setScore(score);

                boolean b = rankService.addRankSong(rankSong);
            }
        }
    }


//    提交歌单评分
    @ResponseBody
    @RequestMapping(value = "/rank/add", method = RequestMethod.POST)
    public Object addRank(HttpServletRequest req){
        JSONObject jsonObject = new JSONObject();
        String songListId = req.getParameter("songListId").trim();
        String consumerId = req.getParameter("consumerId").trim();
        String score = req.getParameter("score").trim();

        Rank rank = new Rank();
        rank.setSongListId(Long.parseLong(songListId));
        rank.setConsumerId(Long.parseLong(consumerId));
        rank.setScore(Integer.parseInt(score));

        boolean res = rankService.addRank(rank);
        if (res){
            jsonObject.put("code", 1);
            jsonObject.put("msg", "评价成功");
            return jsonObject;
        }else {
            jsonObject.put("code", 0);
            jsonObject.put("msg", "评价失败");
            return jsonObject;
        }
    }

    // 提交歌曲评分
    @ResponseBody
    @RequestMapping(value = "/rank/addSongScore", method = RequestMethod.POST)
    public Object addSongScore(HttpServletRequest req){
        JSONObject jsonObject = new JSONObject();
        String songId = req.getParameter("songId").trim();
        String consumerId = req.getParameter("consumerId").trim();
        String score = req.getParameter("score").trim();

        RankSong rankSong = new RankSong();
        rankSong.setSongId(Long.parseLong(songId));
        rankSong.setConsumerId(Long.parseLong(consumerId));
        rankSong.setScore(Integer.parseInt(score));

        Integer originalScore = rankService.rankSongScore(rankSong.getSongId(), rankSong.getConsumerId());

        if(originalScore != null) {
            boolean success =rankService.updateRankSong(rankSong);
            if(success) {
                jsonObject.put("code", 1);
                jsonObject.put("msg", "更新成功");
            } else {
                jsonObject.put("code", 0);
                jsonObject.put("msg", "更新失败");
            }
            return jsonObject;
        }

        boolean res = rankService.addRankSong(rankSong);
        if (res){
            jsonObject.put("code", 1);
            jsonObject.put("msg", "评价成功");
            return jsonObject;
        }else {
            jsonObject.put("code", 0);
            jsonObject.put("msg", "评价失败");
            return jsonObject;
        }
    }

//    获取指定歌单的平均评分
    @RequestMapping(value = "/rank", method = RequestMethod.GET)
    public Object rankOfSongListId(HttpServletRequest req){
        String songListId = req.getParameter("songListId");
        return rankService.rankOfSongListId(Long.parseLong(songListId));
    }

    //    获取用户对指定歌曲的评分
    @RequestMapping(value = "/rank/getSongScore", method = RequestMethod.GET)
    public Object rankSongScore(HttpServletRequest req){
        String songId = req.getParameter("songId");
        String consumerId = req.getParameter("consumerId");
        return rankService.rankSongScore(Long.parseLong(songId), Long.parseLong(consumerId));
    }
}
