package com.example.emb.entity.pjo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@ApiModel(value="针对学生的作业表，包含成绩", description="")
public class StuWorkList {

    private Integer id;


    private int workid;

    private String workName;


    private Integer groupId;


    private Double repeatRate;


    private String workDoc;

    private String video;

    private Double mark;

    private String zip;

    private String modifiedTime;

    private String  finishTime;

    private double score;
}
