package com.example.emb.entity.pjo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@ApiModel(value="包含小组人员", description="")
public class MyGroup {
    private int id;

    private Integer classId;
    private String className;

    private Integer TeachingClassId;

    private String TeachingClassName;

    private Integer groupNum;

    private String GroupName;

    private int year;

    private String members;

    private Date modifiedtime;

}
