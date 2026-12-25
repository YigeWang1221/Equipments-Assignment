package com.example.emb.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;

import java.io.Serializable;
import javax.persistence.Column;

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
@ApiModel(value = "Classtable对象", description = "")
public class Classtable implements Serializable {

    private static final long serialVersionUID = 1L;
    //出现错误使用 truncate table classtable
    @TableId(value = "classId", type = IdType.AUTO)
    @Column(insertable = false)
    private Integer classId;

    @TableField("className")
    private String className;

    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @TableField("modifiedTime")
    private Date modifiedTime;

    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @TableField("endTime")
    private Date endTime;

    //表示届数，入学时间
    @TableField("year")
    private int year;

    //用于判断是不是教学班级用的，默认不是，填充0
    //修改 ==0 arm班级 ==1 IOT班级 ==2 行政班级
    @TableField("classType")
    private int classType;

}
