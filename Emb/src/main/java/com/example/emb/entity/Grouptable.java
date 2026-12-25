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
@ApiModel(value="Grouptable对象", description="")
public class Grouptable implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private int id;

    @TableField("classId")
    private Integer classId;

    @TableField("className")
    private String className;

    /**
     * todo
     * 修改，增加加学班级的id和名称
     */
    @TableField("TeachingClassId")
    private Integer TeachingClassId;

    @TableField("TeachingClassName")
    private String TeachingClassName;


    //小组中的人员数量
    @TableField("groupNum")
    private Integer groupNum;

    @TableField("GroupName")
    private String GroupName;

    @TableField("year")
    private int year;

    private Date modifiedtime;


}
