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
@ApiModel(value="借用表格，拓展版本", description="")
public class MyBorrow {

    private Integer id;


    private Integer mId;

    private String mName;

    //总数
    private Integer mLeftNumber;

    private  String StuName;


    private Long StuId;


    private String browTime;

    //0 申请中 1借用中 2 已归还 3拒绝申请
    private Integer isReturned;

    private int broNum;
}
