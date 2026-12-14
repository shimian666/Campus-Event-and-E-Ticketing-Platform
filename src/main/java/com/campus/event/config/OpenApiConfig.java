package com.campus.event.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 在线接口文档（文档 3.9）：Springdoc 从 Controller 与 DTO 的注解生成 OpenAPI 3。
 *
 * <p>三个约定写进文档首页，前端与 Postman 都按它处理：
 * <ul>
 *   <li>业务结果看响应体的 {@code code}，不看 HTTP 状态码——业务异常一律 200 + 非 0 code；</li>
 *   <li>鉴权是 {@code Authorization: Bearer <token>}，注册、登录、支付回调三条除外；</li>
 *   <li>报名、下单、支付回调带 {@code Idempotency-Key} 头，重试必须复用同一个值。</li>
 * </ul>
 *
 * <p>地址：Swagger UI {@code /swagger-ui/index.html}，原始文档 {@code /v3/api-docs}。
 * 两者已在 {@link WebMvcConfig} 里对 TokenInterceptor 放行，不需要令牌即可打开。
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI campusEventOpenApi() {
        String description = """
                校园大型活动报名与电子票务平台后端接口，共 79 条，与需求文档附录 A 一一对应。

                **统一响应**：所有接口返回 {code, message, data} 三个字段；业务异常以 HTTP 200 + 非 0 code 返回，
                只有 401 未登录、403 越权、404 路径不存在、405 方法不支持、500 服务端异常使用非 200 状态码。
                code 与错误码的对应关系见需求文档 3.6 节。

                **鉴权**：除 POST /api/auth/register、POST /api/auth/login、POST /api/payments/callback 以外，
                其余接口都要在请求头带 Authorization: Bearer <token>。
                GET /api/events/**、GET /api/sessions/{id}、GET /api/ticket-types/{id} 等公开读接口不带令牌也可访问。

                **幂等**：POST /api/registrations、POST /api/orders、POST /api/payments/callback 需要
                Idempotency-Key 请求头（UUID），重试时复用同一个值；服务端以唯一索引兜底。

                **格式**：时间统一 yyyy-MM-dd HH:mm:ss；金额为字符串（两位小数），前端不做运算。

                **一组成功示例**：GET /api/events/1

                    {"code":0,"message":"OK","data":{"id":1,"title":"2026 级新生开学典礼","status":"PUBLISHED"}}

                **一组失败示例**：POST /api/registrations（票种已售罄）

                    {"code":40002,"message":"该票种已售罄","data":null}

                在线调试：Swagger UI 打开 /swagger-ui/index.html，原始文档 /v3/api-docs；
                静态集合 docs/api/postman_collection.json 可导入 Postman，变量 baseUrl 与 token 已预置。
                """;

        return new OpenAPI()
                .info(new Info()
                        .title("校园大型活动报名与电子票务平台 API")
                        .version("1.0.0")
                        .description(description))
                .servers(List.of(new Server().url("http://localhost:8080").description("本地开发")))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("登录接口返回的 token，填入时不需要再写 Bearer 前缀")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }
}
