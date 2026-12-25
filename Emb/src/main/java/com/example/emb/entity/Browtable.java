package com.example.emb.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.models.auth.In;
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
@ApiModel(value="Browtable对象", description="")
public class Browtable implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId( value = "id", type = IdType.AUTO)
    private Integer id;

    @TableField("mId")
    private Integer mId;

    @TableField("StuId")
    private Long StuId;

    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @TableField("browTime")
    private Date browTime;

    //0 申请中 1借用中 2 已归还 3拒绝申请
    @TableField("isReturned")
    private Integer isReturned;

    @TableField("broNum")
    private int broNum;


}
