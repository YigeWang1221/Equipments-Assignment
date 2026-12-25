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
@ApiModel(value="Stuworktable对象", description="")
public class Stuworktable implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId( value = "id", type = IdType.AUTO)
    private Integer id;

    @TableField("workid")
    private int workid;

    @TableField("groupId")
    private Integer groupId;

    @TableField("repeatRate")
    private Double repeatRate;

    @TableField("workDoc")
    private String workDoc;

    @TableField("video")
    private String video;
    @TableField("mark")
    private Double mark;
    @TableField("zip")
    private String zip;

    @TableField("finishTime")
    private Date finishTime;


}
