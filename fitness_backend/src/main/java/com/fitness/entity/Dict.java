package com.fitness.entity;

import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 字典表（对应数据库表 t_dict）
 */
@Data
@TableName("t_dict")
public class Dict {
    /** 字典ID */
    @com.baomidou.mybatisplus.annotation.TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    /** 字典类型 */
    private String dictType;

    /** 字典编码 */
    private String dictCode;

    /** 字典名称 */
    private String dictName;

    /** 显示顺序 */
    private Integer sort;

    /** 是否启用 */
    private Integer enabled;

}