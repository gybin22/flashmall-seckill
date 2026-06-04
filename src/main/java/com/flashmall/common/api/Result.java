package com.flashmall.common.api;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result<T> {
    /** 业务状态码。0 表示成功；非 0 表示失败。 */
    private Integer code;
    /** 返回给前端的提示信息。 */
    private String message;
    /** 接口真正返回的数据主体，使用泛型 T 适配不同接口。 */
    private T data;

    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "success", data);
    }

    public static Result<Void> ok() {
        return new Result<>(0, "success", null);
    }

    public static <T> Result<T> fail(Integer code, String message) {
        return new Result<>(code, message, null);
    }
}
