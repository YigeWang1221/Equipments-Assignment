package com.example.emb.entity.pjo;

import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@ApiModel(value = "简易对象，作业小组信息", description = "")
public class WorkGroup {
    private static final long serialVersionUID = 1L;

    //上交的作业Id
    private Integer stuWorkId;

    //小组人员数量
    private Integer groupNum;
    //小组名称
    private String groupName;
    //小组Id
    private Integer groupId;

    //完成时间finishTime
    private Date FinishTime;

//    //教师设置的截至时间
//    private Date DDL;

    //查重结果
    private Double checkResult;

    //查重是否达标
    private Boolean isAchieve;

    //小组中的成员，用逗号隔开
    private String members;

    //得到的分数
    private Double Score;
}
