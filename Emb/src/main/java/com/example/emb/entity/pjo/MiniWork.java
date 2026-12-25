package com.example.emb.entity.pjo;

import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.util.Date;
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@ApiModel(value="简易对象，作业信息", description="")
public class MiniWork {

    Integer workId;

    private Date modifiedTime;

    private Date endTime;

    //查重是不是完成了
    private Integer isFinished;

    //是不是到达截至日期了
    private Integer isFinal;

    //名称
    private String Name;

    //查重率
    private Double Rate;

    //你的查重率
    private Double MyRate;

}
