package com.example.demo.controller;

import com.alibaba.fastjson.JSONObject;
import com.example.demo.config.FileLocation;
import com.example.demo.dao.AreaMapper;
import com.example.demo.dao.ProvinceMapper;
import com.example.demo.domain.*;
import com.example.demo.service.CollectService;
import com.example.demo.service.impl.ConsumerServiceImpl;
import com.example.demo.service.impl.RankServiceImpl;
import com.example.demo.service.impl.SingerServiceImpl;
import com.example.demo.service.impl.SongServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.servlet.http.HttpServletRequest;
import java.io.File;
import java.io.IOException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@Controller
public class SingerController {

    @Autowired
    private SingerServiceImpl singerService;
    @Autowired
    private RankServiceImpl rankService;
    @Autowired
    private ConsumerServiceImpl consumerService;
    @Autowired
    private SongServiceImpl songService;
    // 方便起见，直接注入mapper
    @Autowired
    private ProvinceMapper provinceMapper;
    @Autowired
    private AreaMapper areaMapper;

    // 定义相似度阈值，用于区分冷启动还是基于用户协同过滤
    private static final double SIMILARITY_VALUE = 0.6;
    // 定义推荐阈值，用于推荐歌曲
    private static final double RECOMMEND_VALUE = 5;
    //该用户的平均评分
    private double userScore;
    // 相似用户的平均评分
    private double avgScore;
    // 定义年龄范围
    private static final int AGE_RANGE = 5;
    // 定义区域梯度相似度
    // 由于距离值只会在 0 到 3 之间，因此只需要 4 个相似度值来完成映射。
    private static final double[] AREA_SIMILARITY = {1, 0.7, 0.4, 0};

    //定义系数
    private static final double X = 0.1;
    private static final double Y = 0.2;
    private static final double Z = 0.3;
    private static final double U = 1 - X - Y - Z;

    // 定义冷启动推荐阈值
    private static final double COLD_VALUE = 0.8;

    @Configuration
    public class MyPicConfig implements WebMvcConfigurer {
        @Override
        public void addResourceHandlers(ResourceHandlerRegistry registry) {
            //registry.addResourceHandler("/img/singerPic/**").addResourceLocations("file:/Users/apple/IdeaProjects/Music_recommend/music-server/img/singerPic/");
            registry.addResourceHandler("/img/singerPic/**").addResourceLocations(FileLocation.fileLocation + "img\\singerPic\\");

        }
    }

    //    添加歌手
    @ResponseBody
    @RequestMapping(value = "/singer/add", method = RequestMethod.POST)
    public Object addSinger(HttpServletRequest req) {
        JSONObject jsonObject = new JSONObject();
        String name = req.getParameter("name").trim();
        String sex = req.getParameter("sex").trim();
        String pic = req.getParameter("pic").trim();
        String birth = req.getParameter("birth").trim();
        String location = req.getParameter("location").trim();
        String introduction = req.getParameter("introduction").trim();

        Singer singer = new Singer();
        DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        Date myBirth = new Date();
        try {
            myBirth = dateFormat.parse(birth);
        } catch (Exception e) {
            e.printStackTrace();
        }
        singer.setName(name);
        singer.setSex(new Byte(sex));
        singer.setPic(pic);
        singer.setBirth(myBirth);
        singer.setLocation(location);
        singer.setIntroduction(introduction);

        boolean res = singerService.addSinger(singer);
        if (res) {
            jsonObject.put("code", 1);
            jsonObject.put("msg", "添加成功");
            return jsonObject;
        } else {
            jsonObject.put("code", 0);
            jsonObject.put("msg", "添加失败");
            return jsonObject;
        }
    }

    /**
     * 对推荐歌曲列表进行优化处理，主要完成两件事：
     * 1. 控制推荐数量：确保最终返回的歌曲不超过10首
     * 2. 日志输出：打印推荐歌曲的详细信息（区分冷启动和正常推荐）
     */
    private List<Song> optimizeSong(Map<Song, Double> songList, Boolean flag) {
        // 1. 获取已排序的推荐列表
        List<Song> finalRecommend = songList.entrySet().stream()
                .sorted(Map.Entry.<Song, Double>comparingByValue().reversed())
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
        if (Boolean.TRUE.equals(flag)) {
            System.out.println("__________歌曲部分:[协同过滤]已推荐" + finalRecommend.size() + "首歌。__________");
        } else if (Boolean.FALSE.equals(flag)) {
            System.out.println("__________歌曲部分:[冷启动]已推荐" + finalRecommend.size() + "首歌。__________");
        } else {
            System.out.println("__________歌曲部分:由于用户未登录，将随机推荐10首歌曲。__________");
        }
        // 2. 不足10首时补充
        if (finalRecommend.size() < 10) {
//            System.out.println("算法推荐了"+finalRecommend.size()+"首歌,其余为随机推荐歌曲。");
            // 安全获取用户听过的歌曲ID集合
            Set<Long> heardSongs = Optional.ofNullable(getCurrentUserId())
                    .map(userId -> rankService.getHistorySong(userId).stream()
                            .map(RankSong::getSongId)
                            .collect(Collectors.toSet()))
                    .orElse(Collections.emptySet());

            // 安全获取候选歌曲
            List<Song> allSongs = Optional.ofNullable(songService.allSong())
                    .orElse(Collections.emptyList());

            List<Song> candidates = allSongs.stream()
                    .filter(Objects::nonNull) // 过滤掉null的Song对象
                    .filter(song -> !songList.containsKey(song))
                    .filter(song -> !heardSongs.contains(song.getId()))
                    .collect(Collectors.toList());

            // 随机补充（确保不超过可用候选数量）
            Collections.shuffle(candidates);
            int needed = Math.min(10 - finalRecommend.size(), candidates.size());
            finalRecommend.addAll(candidates.subList(0, needed));
        }

        return finalRecommend.stream().limit(10).collect(Collectors.toList());
    }

    // 安全获取当前用户ID
    private Long getCurrentUserId() {
        try {
            HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
            String userId = request.getParameter("userId");
            return (userId != null && !"null".equals(userId)) ? Long.parseLong(userId) : null;
        } catch (Exception e) {
            return null;
        }
    }

    //    基于用户的协同过滤推荐算法，
//    主要功能是：
//    根据用户的历史评分数据，推荐可能喜欢的歌曲。
//    处理流程包含：未登录用户处理、冷启动策略、相似用户计算和评分预测。
    @RequestMapping(value = "/singer/getRecommendSong", method = RequestMethod.GET)
    public Object recommendSong(HttpServletRequest req) {
        List<Song> recommendSong = new ArrayList<Song>();
        Map<Song, Double> recommendSongMap = new HashMap<>();
        String userId = req.getParameter("userId").trim();

        // 1. 未登录用户处理
        // 逻辑：当用户未登录时，返回所有歌曲并赋予默认评分1.0
        // 输出：所有歌曲的随机推荐（通过后续的optimizeSong处理）
        if (("null").equals(userId)) {
            System.out.println("没有用户登录!");
            // 使用Optional确保songs不为null
            List<Song> songs = Optional.ofNullable(songService.allSong()).orElse(Collections.emptyList());
            Map<Song, Double> songMap = songs.stream()
                    .collect(Collectors.toMap(
                            song -> song, // 键映射函数：使用 Song 对象本身作为键
                            song -> 1.0   // 值映射函数：为每个 Song 对象赋予 Double 值 1.0
                    ));
            return optimizeSong(songMap, null);
        }

        long consumerId = Long.parseLong(userId);
        Map<Integer, List<RankSong>> userMap = new TreeMap<>();

        // 查询所有其他用户的历史评分歌曲数据（排除当前用户）
        List<Consumer> consumers = consumerService.allUser();
        consumers.forEach(consumer -> {
            if ((long) consumer.getId() != consumerId) {
                List<RankSong> historySong = rankService.getHistorySong(consumer.getId());//获取用户的歌曲评价记录
                userMap.put(consumer.getId(), historySong);
            }
        });
        List<RankSong> historySong = rankService.getHistorySong(consumerId);//当前用户评分数据

        // 用户评分历史数据为空直接判断为cold start
        if (historySong == null || historySong.size() == 0) {
            System.out.println("历史歌单数据为空");
            recommendSong = optimizeSong(coldStart(consumerId), false);
            return recommendSong;
        }

        List<Long> songList = historySong.stream().map(RankSong::getSongId)
                .collect(Collectors.toList());
        Collections.sort(songList);


        List<Integer> similarUser = new ArrayList<>();// 存储相似用户id列表
        Set<Long> currentUserSongs = new HashSet<>(songList); // 当前用户听过的歌曲集合
        System.out.println("======歌曲部分：[协同过滤]条件判定中<基于评分范围的Jaccard相似度>======");
//        循环遍历所有其他用户的评分记录（键值对）
        for (Map.Entry<Integer, List<RankSong>> entry : userMap.entrySet()) {
            Integer otherUserId = entry.getKey();
            List<RankSong> otherUserSongs = entry.getValue();

            // (1). 计算共同评价的歌曲数量（转为流-取出每首歌的id-只保留当前用户也听过的歌-统计数量）
            long commonSongs = otherUserSongs.stream()
                    .map(RankSong::getSongId)
                    .filter(currentUserSongs::contains)
                    .count();

            // (2). 计算Jaccard相似度（两个集合的交集与并集的比例）
            Set<Long> otherUserSongSet = otherUserSongs.stream()
                    .map(RankSong::getSongId)
                    .collect(Collectors.toSet());

            double jaccard = (double) commonSongs /
                    (currentUserSongs.size() + otherUserSongSet.size() - commonSongs);

            // (3). 筛选条件（还可以：commonSongs >= 3）
            if (jaccard > 0.3 || commonSongs >= 3) {  // 条件可调整
                similarUser.add(otherUserId);
                System.out.println("用户:" + otherUserId +
                        " 共评歌曲数:" + commonSongs +
                        " Jaccard相似度:" + String.format("%.2f", jaccard));
            }
        }

        // 先判断是否有相似用户,没有就进行冷启动推荐
        if (similarUser.size() == 0) {
//            System.out.println("没有相似用户");
            recommendSong = optimizeSong(coldStart(consumerId), false);
            return recommendSong;
        }

        System.out.println("======歌曲部分：[协同过滤]条件判定中<基于评分值的余弦相似度>======");

        // 每个用户和该用户的相似度
        TreeMap<Double, Integer> similarMap = new TreeMap<Double, Integer>();
        // 用户的平均评分
        HashMap<Integer, Double> avgUserMap = new HashMap<>();

        similarUser.forEach(id -> {
            List<RankSong> rankSongs = userMap.get(id);
            //计算两个用户评分的余弦相似度
            double similarity = cosSimilarityScore(historySong, rankSongs);
//            System.out.println("用户"+id+"的余弦相似度："+similarity);
            if (similarity >= SIMILARITY_VALUE) {
                similarMap.put(similarity, id);
                avgUserMap.put(id, avgScore);
                System.out.println("用户:" + id + " 余弦相似度" + String.format("%.4f", similarity) + "所听的歌曲:");
                userMap.get(id).forEach(rankSong -> {
                    System.out.print(rankSong.getSongId() + ",");
                });
                System.out.println("");
            }
        });

        if (similarMap.size() == 0) {
            System.out.println("==协同过滤END[相似用户达不到推荐的阈值]==");
            recommendSong = optimizeSong(coldStart(consumerId), false);
            return recommendSong;
        }

        // 计算该用户没有打过分的歌曲
        List<Song> songs = songService.allSong();

        for (Song song : songs) {
            boolean flag = false;
//            songList:当前用户评分过的歌
            for (long songId : songList) {
                if (song.getId() == songId) {
                    flag = true;
                    break;
                }
            }
            //如果该用户没评分过这首歌，那么就计算该用户对这首歌的预估评分
            if (!flag) {
                double denominator = 0;
                double member = 0;
                //标记相似用户也没听过
                boolean isListen = false;
                // 取到相似用户的打分
                for (Double it : similarMap.keySet()) {
                    // 拿到相似用户的平均评分
                    Integer tempId = similarMap.get(it);
                    Double avgScore = avgUserMap.get(tempId);
                    // 查询该相似用户对这首歌的评分
                    Integer similarScore = rankService.rankSongScore(song.getId(), tempId);
                    // 若该用户也没听过，则跳过
                    if (similarScore == null) {
                        continue;// 跳过未评分的用户，但继续处理其他用户
                    }
                    denominator += it;
                    member += it * (similarScore - avgScore); // 去绝对值
                }
//                检查是否有有效评分
                if (denominator == 0) {
                    continue;
                }
                double recommendScore = 0;
                if (denominator != 0) {
                    recommendScore = member / denominator;
                }
                recommendScore += userScore;
                //如果该歌曲的预估评分大于设定的推荐阈值，则加入推荐列表
//                if (recommendScore > RECOMMEND_VALUE) {
                recommendSong.add(song);
                recommendSongMap.put(song, recommendScore);
//                }
            }
        }

        return optimizeSong(recommendSongMap, true);
    }

    //        计算两个用户对歌曲评分的余弦相似度，并加入了惩罚因子来调整热评歌曲的影响。最终返回的相似度值会减去0.25作为调整。
    private double cosSimilarityScore(List<RankSong> historySong, List<RankSong> rankSongs) {
        // 定义分母和分子
        double denominatorSum1 = 0, denominatorSum2 = 0;
        double member = 0;
        //初始化平均值
        avgScore = 0;
        userScore = 0;

        for (RankSong rs : historySong) {
            for (RankSong rss : rankSongs) {
                if (rs.getSongId() == rss.getSongId()) {
                    //计算惩罚因子,降低热评歌曲的影响
                    int count = rankService.selectCountBysongId(rs.getSongId());
                    double punishValue = 1.0 / (Math.log10(1 + count));

                    member += rs.getScore() * rss.getScore() * punishValue;
                    denominatorSum1 += rs.getScore() * rs.getScore();
                    denominatorSum2 += rss.getScore() * rss.getScore();
                    avgScore += rss.getScore();
                }
            }
            userScore += rs.getScore();
        }
        userScore /= historySong.size();
        avgScore /= historySong.size();
        double similarity = member / Math.sqrt(denominatorSum1) / Math.sqrt(denominatorSum2);
        return similarity - 0.25;
    }

    //      冷启动
    private Map<Song, Double> coldStart(long consumerId) {
        System.out.println("=====歌曲部分：不满足协同过滤条件，进入[冷启动推荐]======");
        // 定义返回值集合
        List<Song> recommendSong = new ArrayList<Song>();
        HashMap<Song, Double> recommendSongMap = new HashMap<>();

        //查询当前用户信息
        List<Consumer> consumers = consumerService.userOfId((int) consumerId);
        Consumer consumer = consumers.get(0);
        // 查询所有用户信息
        List<Consumer> consumerList = consumerService.allUser();

        // 提前计算出区域
        int userBelongArea = provinceMapper.selectArea(consumer.getLocation());
        String distance = areaMapper.selectDistance(userBelongArea);
        String[] distances = distance.split(",");

        for (Consumer c : consumerList) {
            if (c.getId() == consumer.getId()) {
                continue;
            }
            // 计算性别相似度
            double sexSimilarity = 0;
            if (c.getSex() == consumer.getSex()) {
                sexSimilarity = 1;
            } else {
                sexSimilarity = 0;
            }
            // 计算年龄相似度
            double ageSimilarity = 0;
            long userTime = consumer.getBirth().getTime();
            long otherTime = c.getBirth().getTime();
            double difference = (double) Math.abs(userTime - otherTime) / (1000L * 3600 * 24 * 365);
            if (difference < AGE_RANGE) {
                ageSimilarity = 1;
            } else {
                ageSimilarity = 5.0 / difference;
            }

            // 计算区域相似度
            int cBelongArea = provinceMapper.selectArea(c.getLocation());
            if (cBelongArea < 1 || cBelongArea > 7) {
                System.out.println("区域ID错误: " + cBelongArea);
                continue; // 跳过无效区域
            }
            int distanceArea = Integer.parseInt(distances[cBelongArea - 1]); // 二者区域间距
            double areaSimilarity = AREA_SIMILARITY[distanceArea]; // 该间距对应的相似度
            double locationSimilarity = areaSimilarity;

            // 根据情绪标签计算相似度
            double emotionsSimilarity = 0;
            emotionsSimilarity = cosSimilarityEmotions(consumer.getEmotions(), c.getEmotions());

            double res = X * sexSimilarity + Y * ageSimilarity + Z * areaSimilarity + U * emotionsSimilarity;
            if (res > COLD_VALUE) {
                System.out.println("发现相似用户" + c.getUsername() + "，性别相似度：" + String.format("%.4f", sexSimilarity) + "，年龄相似度" + String.format("%.4f", ageSimilarity) + "，区域相似度" + String.format("%.4f", locationSimilarity) + "，情绪相似度" + String.format("%.4f", emotionsSimilarity) + "，res的值是" + String.format("%.4f", res));
                // 查询被推荐用户c所评价的歌
                List<RankSong> cHistory = rankService.getHistorySong(c.getId());
                System.out.print("所评价的歌曲有:");
                cHistory.forEach(rankSong -> {
                    System.out.print(rankSong.getSongId() + ",");
                });
                System.out.println("");
                List<RankSong> userHistory = rankService.getHistorySong(consumer.getId());
                HashMap<Song, Double> ans = new HashMap<>();
                // 排除当前用户评价过的歌曲
                if (cHistory != null) {
                    for (RankSong crs : cHistory) {
                        if (userHistory != null) {
                            if (userHistory.contains(crs)) {
                                continue;
                            }
                            List<Song> song = songService.songOfId(crs.getSongId().intValue());
                            if (song != null && !song.isEmpty() && crs.getScore() > 5) {
                                // 精确比较歌曲ID（不依赖equals()）
                                boolean isDuplicate = recommendSongMap.keySet().stream()
                                        .anyMatch(s -> s.getId() == song.get(0).getId());

                                if (!isDuplicate) {
                                    recommendSong.add(song.get(0));
                                    recommendSongMap.put(song.get(0), (double) crs.getScore());
                                    System.out.println("[冷启动] 新增推荐: 歌曲Id_" + song.get(0).getId() + " 评分:" + crs.getScore());
                                }
//                                else {
//                                    System.out.println("[冷启动] 跳过重复: " + song.get(0).getId() +
//                                            " 已有评分:" + recommendSongMap.get(song.get(0)));
//                                }
                            }
                        }
                    }
                }
            }
        }
        return recommendSongMap;
    }

    //      计算两个用户情绪标签的余弦相似度，衡量他们的情绪偏好相似性
    private double cosSimilarityEmotions(String userEmotions, String otherEmotions) {
        String[] user = init(userEmotions);
        String[] other = init(otherEmotions);

        double member = 0;
        for (int i = 1; i < 10; i++) {
            member += Integer.parseInt(user[i]) * Integer.parseInt(other[i]);
        }

        int userLength = Math.max(1, userEmotions.split(",").length); // 避免除零
        int otherLength = Math.max(1, otherEmotions.split(",").length);
        double emotionsSimilarity = member / (Math.sqrt(userLength) * Math.sqrt(otherLength));

        return emotionsSimilarity;
    }

    //    情绪状态初始化
    private String[] init(String emotions) {
        String[] split = emotions.split(",");
        String[] emotionArray = new String[10];
        // 保持索引1-9的初始化（兼容原有逻辑）
        for (int i = 1; i < 10; i++) emotionArray[i] = "0";
        for (String it : split) {
            try {
                int index = Integer.parseInt(it);
                if (index >= 1 && index < 10) { // 保持原有标签范围
                    emotionArray[index] = "1";
                }
            } catch (Exception e) {
                System.err.println("忽略无效情绪标签: " + it); // 不中断流程
            }
        }
        return emotionArray;
    }


    //    返回所有歌手
    @RequestMapping(value = "/singer", method = RequestMethod.GET)
    public Object allSinger() {
        return singerService.allSinger();
    }

    //    根据歌手名查找歌手
    @RequestMapping(value = "/singer/name/detail", method = RequestMethod.GET)
    public Object singerOfName(HttpServletRequest req) {
        String name = req.getParameter("name").trim();
        return singerService.singerOfName(name);
    }

    //    根据歌手性别查找歌手
    @RequestMapping(value = "/singer/sex/detail", method = RequestMethod.GET)
    public Object singerOfSex(HttpServletRequest req) {
        String sex = req.getParameter("sex").trim();
        return singerService.singerOfSex(Integer.parseInt(sex));
    }

    //    删除歌手
    @RequestMapping(value = "/singer/delete", method = RequestMethod.GET)
    public Object deleteSinger(HttpServletRequest req) {
        String id = req.getParameter("id");
        return singerService.deleteSinger(Integer.parseInt(id));
    }

    //    更新歌手信息
    @ResponseBody
    @RequestMapping(value = "/singer/update", method = RequestMethod.POST)
    public Object updateSingerMsg(HttpServletRequest req) {
        JSONObject jsonObject = new JSONObject();
        String id = req.getParameter("id").trim();
        String name = req.getParameter("name").trim();
        String sex = req.getParameter("sex").trim();
        String pic = req.getParameter("pic").trim();
        String birth = req.getParameter("birth").trim();
        String location = req.getParameter("location").trim();
        String introduction = req.getParameter("introduction").trim();

        Singer singer = new Singer();
        DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        Date myBirth = new Date();
        try {
            myBirth = dateFormat.parse(birth);
        } catch (Exception e) {
            e.printStackTrace();
        }
        singer.setId(Integer.parseInt(id));
        singer.setName(name);
        singer.setSex(new Byte(sex));
        singer.setPic(pic);
        singer.setBirth(myBirth);
        singer.setLocation(location);
        singer.setIntroduction(introduction);

        boolean res = singerService.updateSingerMsg(singer);
        if (res) {
            jsonObject.put("code", 1);
            jsonObject.put("msg", "修改成功");
            return jsonObject;
        } else {
            jsonObject.put("code", 0);
            jsonObject.put("msg", "修改失败");
            return jsonObject;
        }
    }

    //    更新歌手头像
    @ResponseBody
    @RequestMapping(value = "/singer/avatar/update", method = RequestMethod.POST)
    public Object updateSingerPic(@RequestParam("file") MultipartFile avatorFile, @RequestParam("id") int id) {
        JSONObject jsonObject = new JSONObject();

        if (avatorFile.isEmpty()) {
            jsonObject.put("code", 0);
            jsonObject.put("msg", "文件上传失败！");
            return jsonObject;
        }
        String fileName = System.currentTimeMillis() + avatorFile.getOriginalFilename();
        String filePath = System.getProperty("user.dir") + System.getProperty("file.separator") + "music-server\\img" + System.getProperty("file.separator") + "singerPic";
        File file1 = new File(filePath);
        if (!file1.exists()) {
            file1.mkdirs();
        }

        File dest = new File(filePath + System.getProperty("file.separator") + fileName);
        String storeAvatorPath = "/img/singerPic/" + fileName;
        try {
            avatorFile.transferTo(dest);
            Singer singer = new Singer();
            singer.setId(id);
            singer.setPic(storeAvatorPath);
            boolean res = singerService.updateSingerPic(singer);
            if (res) {
                jsonObject.put("code", 1);
                jsonObject.put("pic", storeAvatorPath);
                jsonObject.put("msg", "上传成功");
                return jsonObject;
            } else {
                jsonObject.put("code", 0);
                jsonObject.put("msg", "上传失败");
                return jsonObject;
            }
        } catch (IOException e) {
            jsonObject.put("code", 0);
            jsonObject.put("msg", "上传失败" + e.getMessage());
            return jsonObject;
        } finally {
            return jsonObject;
        }
    }
/*    @ResponseBody
    @RequestMapping(value = "/singer/avatar/update", method = RequestMethod.POST)
    public Object updateSingerPic(@RequestParam("file") MultipartFile avatorFile, @RequestParam("id")int id){
        JSONObject jsonObject = new JSONObject();

        if (avatorFile.isEmpty()) {
            jsonObject.put("code", 0);
            jsonObject.put("msg", "文件上传失败！");
            return jsonObject;
        }
        String fileName = System.currentTimeMillis() + avatorFile.getOriginalFilename();
        String filePath = System.getProperty("user.dir") + System.getProperty("file.separator") + "img" + System.getProperty("file.separator") + "singerPic";
        File file1 = new File(filePath);
        if (!file1.exists()){
            file1.mkdirs(); // 使用 mkdirs() 来创建所有必需的父目录
        }

        File dest = new File(filePath, fileName); // 直接使用 File 构造函数来添加文件名
        String storeAvatorPath = "/img/singerPic/" + fileName;
        try {
            avatorFile.transferTo(dest);
            Singer singer = new Singer();
            singer.setId(id);
            singer.setPic(storeAvatorPath);
            boolean res = singerService.updateSingerPic(singer);
            if (res){
                jsonObject.put("code", 1);
                jsonObject.put("pic", storeAvatorPath);
                jsonObject.put("msg", "上传成功");
                return jsonObject;
            }else {
                jsonObject.put("code", 0);
                jsonObject.put("msg", "上传失败");
                return jsonObject;
            }
        }catch (IOException e){
            jsonObject.put("code", 0);
            jsonObject.put("msg", "上传失败: " + e.getMessage());
            return jsonObject;
        }
    }*/
}

