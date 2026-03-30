package com.example.demo.domain;


import java.io.Serializable;

public class RankSong {

    private Long id;

    private Long songId;

    private Long consumerId;

    private Integer score;


    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSongId() {
        return songId;
    }

    public void setSongId(Long songId) {
        this.songId = songId;
    }

    public Long getConsumerId() {
        return consumerId;
    }

    public void setConsumerId(Long consumerId) {
        this.consumerId = consumerId;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    @Override
    public String toString() {
        return "RankSong{" +
                "id=" + id +
                ", songId=" + songId +
                ", consumerId=" + consumerId +
                ", score=" + score +
                '}';
    }
}