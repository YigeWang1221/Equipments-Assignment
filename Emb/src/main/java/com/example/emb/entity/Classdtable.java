package com.example.emb.entity;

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
@ApiModel(value="Classdtable(教学班级)", description="")
public class Classdtable implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId( value = "id", type = IdType.AUTO)
    private Integer id;

    @TableField("classId")
    private int classId;

    @TableField("className")
    private String className;

    /**
     * 修改，增加加学班级的名称和时间，删除学生信息，独立成另一张表
     */
    @TableField("TeachingClassName")
    private String TeachingClassName;

    @TableField("Year")
    private int year;



}
