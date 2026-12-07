package com.example.notehub.common;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;
import org.postgresql.util.PGobject;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * float[] 与 pgvector 的 vector 类型之间的 MyBatis 类型转换器。
 *
 * <p>pgvector 的 JDBC 驱动默认把 vector 列读成 {@link PGobject}（文本形如
 * {@code [0.1,0.2,...]}），不会自动转成 float[]。本 TypeHandler 负责双向转换：
 * <ul>
 *   <li>写库：把 float[] 序列化成 PGobject，类型标识为 {@code vector}；</li>
 *   <li>读库：把 PGobject 的文本值解析回 float[]。</li>
 * </ul>
 *
 * <p>使用方式：在 Mapper 的字段上标注
 * {@code @TableField(typeHandler = VectorTypeHandler.class)}，或在 SQL 的
 * resultMap 里配置。本类通过 {@link MappedTypes} 自动注册到 float[] 类型，
 * 简化配置。</p>
 */
@MappedTypes(float[].class)
public class VectorTypeHandler extends BaseTypeHandler<float[]> {

    /**
     * 向量文本形如 "[0.1,0.2,0.3]"，去掉两端方括号后按逗号切分。
     */
    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, float[] parameter, JdbcType jdbcType)
            throws SQLException {
        PGobject pgObject = new PGobject();
        pgObject.setType("vector");
        pgObject.setValue(toVectorString(parameter));
        ps.setObject(i, pgObject);
    }

    @Override
    public float[] getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return parse(rs.getString(columnName));
    }

    @Override
    public float[] getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return parse(rs.getString(columnIndex));
    }

    @Override
    public float[] getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return parse(cs.getString(columnIndex));
    }

    /**
     * 把 float[] 转成 pgvector 文本格式 "[x,y,z]"。
     */
    private String toVectorString(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }

    /**
     * 解析 pgvector 文本 "[x,y,z]" 为 float[]。
     *
     * @param value 数据库读出的原始文本，可能为 null
     */
    private float[] parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.startsWith("[")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.endsWith("]")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isBlank()) {
            return new float[0];
        }
        String[] parts = trimmed.split(",");
        float[] result = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = Float.parseFloat(parts[i].trim());
        }
        return result;
    }
}
