package cn.training.ticketing.payment.controller;

import cn.dev33.satoken.annotation.*;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.entity.PaymentRecord;
import cn.training.ticketing.common.dto.PaymentCreateDTO;
import cn.training.ticketing.common.vo.PaymentVO.Checkout;
import cn.training.ticketing.payment.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.*;

/** 购票人只能读取自己的流水。管理员异常清单使用独立权限点。 */
@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService service;

    @PostMapping("/alipay/create")
    @SaCheckPermission("payment:order:create")
    public Result<Checkout> create(@Valid @RequestBody PaymentCreateDTO dto) {
        return Result.success(service.create(dto.orderId()));
    }

    /** 浏览器整页跳转无法附带 Bearer 请求头，改为验证一次性凭据。 */
    @SaIgnore
    @GetMapping("/alipay/checkout/{token}")
    public ResponseEntity<Void> checkout(@PathVariable UUID token) {
        return ResponseEntity.status(303).cacheControl(CacheControl.noStore()).header("Referrer-Policy","no-referrer")
                .location(URI.create(service.redeem(token))).build();
    }

    @GetMapping("/status/{id}")
    @SaCheckPermission("payment:order:status")
    public Result<PaymentRecord> status(@PathVariable String id) { return Result.success(service.owned(id)); }

    @PostMapping("/query/{id}")
    @SaCheckPermission("payment:order:query")
    public Result<PaymentRecord> query(@PathVariable String id) {
        service.reconcile(service.owned(id));
        return Result.success(service.owned(id));
    }

    @GetMapping("/records")
    @SaCheckPermission("payment:record:list")
    public Result<List<PaymentRecord>> records(@RequestParam(defaultValue="1") int page) {
        return Result.success(service.records(page));
    }

    @GetMapping("/records/{id}")
    @SaCheckPermission("payment:record:detail")
    public Result<PaymentRecord> detail(@PathVariable String id) { return Result.success(service.owned(id)); }

    @GetMapping("/exceptions")
    @SaCheckPermission("payment:record:manage")
    public Result<List<PaymentRecord>> exceptions() { return Result.success(service.exceptions()); }
}
