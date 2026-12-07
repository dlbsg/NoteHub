package com.example.notehub.common;

import org.junit.jupiter.api.Test;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * VectorTypeHandler 单元测试：验证 float[] 与 pgvector 文本之间的转换。
 *
 * <p>写方向验证 {@link PreparedStatement#setObject} 收到正确类型的 PGobject；
 * 读方向验证 "[x,y,z]" 文本被正确解析回 float[]。</p>
 */
class VectorTypeHandlerTest {

    private final VectorTypeHandler handler = new VectorTypeHandler();

    /**
     * 写入：float[] 应被封装成 PGobject 交给 JDBC，类型标识为 vector。
     */
    @Test
    void setNonNullParameter_shouldSetPgObjectWithVectorType() throws Exception {
        PreparedStatement ps = mock(PreparedStatement.class);
        handler.setNonNullParameter(ps, 1, new float[]{1.0f, 2.5f, 3.0f}, null);

        var captor = org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(ps).setObject(eq(1), captor.capture());
        Object value = captor.getValue();
        // 值应为 PGobject，其类型为 vector，文本为 [1.0,2.5,3.0]
        org.postgresql.util.PGobject pg = (org.postgresql.util.PGobject) value;
        assertArrayEquals(new String[]{"vector"}, new String[]{pg.getType()});
        assertArrayEquals(new String[]{"[1.0,2.5,3.0]"}, new String[]{pg.getValue()});
    }

    /**
     * 读取（ResultSet 列名）："[0.1,0.2,0.3]" 应解析回 float[]。
     */
    @Test
    void getNullableResult_byColumnName_shouldParseVector() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getString("embedding")).thenReturn("[0.1,0.2,0.3]");

        float[] result = handler.getNullableResult(rs, "embedding");

        assertArrayEquals(new float[]{0.1f, 0.2f, 0.3f}, result, 0.0001f);
    }

    /**
     * 读取（ResultSet 索引）：同上。
     */
    @Test
    void getNullableResult_byColumnIndex_shouldParseVector() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getString(3)).thenReturn("[-1.5,0,2.0]");

        float[] result = handler.getNullableResult(rs, 3);

        assertArrayEquals(new float[]{-1.5f, 0f, 2.0f}, result, 0.0001f);
    }

    /**
     * 读取 null：应返回 null。
     */
    @Test
    void getNullableResult_nullValue_shouldReturnNull() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getString(anyString())).thenReturn(null);

        assertNull(handler.getNullableResult(rs, "embedding"));
    }
}
