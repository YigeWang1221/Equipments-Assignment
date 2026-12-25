package com.example.emb.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@ApiModel(value="教师对象", description="")
public class Teacher implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId( value = "id", type = IdType.AUTO)
    private Integer id;

    @TableField("TeacherUid")
    private String TeacherUid;

    @TableField("TeacherPass")
    private String TeacherPass;

}
