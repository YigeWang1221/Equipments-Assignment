package com.example.emb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@ApiModel(value="Classdstutable(教学班级)", description="")
public class Classdstutable implements Serializable {
    /**
     * 写入到数据库,教学班级的所有内容
     */
    private static final long serialVersionUID = 1L;
    @TableId( value = "id", type = IdType.AUTO)
    private Integer id;

    //行政班级的
    @TableField("classId")
    private int classId;

    @TableField("className")
    private String className;

    //教学班级的
    @TableField("TeachingClassId")
    private int TeachingClassId;

    @TableField("TeachingClassName")
    private String TeachingClassName;


    @TableField("stuId")
    private Long stuId;

    @TableField("stuName")
    private String stuName;

    @TableField("groupId")
    private Integer groupId;

    @TableField("groupName")
    private String groupName;

}
