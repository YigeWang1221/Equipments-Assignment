package com.example.emb.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.TableId;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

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
@ApiModel(value="Showworktable对象", description="")
public class Showworktable implements Serializable {

    private static final long serialVersionUID = 1L;
    @TableId( value = "id", type = IdType.AUTO)
    private Integer id;

    @TableField("workName")
    private String workName;

    @TableField("workId")
    private Integer workId;

    //借用modifiedtime用于年份的确定
    @TableField("modifiedTime")
    private String modifiedTime;

    @TableField("classId")
    private Integer classId;

    @TableField("photo")
    private String photo;

    @TableField("isFinal")
    private Integer isFinal;

    @TableField("zip")
    private String zip;

    @TableField("video")
    private String video;

    @TableField("workDoc")
    private String workDoc;

    @TableField("StuName")
    private String StuName;

    @TableField("groupId")
    private int groupId;

    @TableField("groupName")
    private String groupName;

    @TableField("classType")
    private Integer classType;




}
