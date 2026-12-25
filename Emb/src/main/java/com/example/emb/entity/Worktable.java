package com.example.emb.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 *
 * </p>
 *
 * @author KLE1NBLUE&LackOxy
 * @since 2023-12-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@ApiModel(value="Worktable对象", description="")
public class Worktable implements Serializable {

    private static final long serialVersionUID = 1L;
    @TableId( value = "id", type = IdType.AUTO)
    private Integer id;

    @TableField("classid")
    private Integer classid;

    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @TableField("modifiedTime")
    private Date modifiedTime;

    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @TableField("endTime")
    private Date endTime;

    @TableField("model")
    private String model;

    @TableField("Workname")
    private String Workname;

    @TableField("detailurl")
    private String detailurl;

    //表示作业查重是不是已经完成了
    @TableField("isFinished")
    private Integer isFinished;

    // ==0 未开始 ==1 进行中 ==2 截至
    //表示作业是非到截至日期了
    @TableField("isFinal")
    private Integer isFinal;

    @TableField("repeatRate")
    private Double repeatRate;

    @TableField("isPushed")
    private Integer isPushed;

}
