package com.example.order.controller;

import com.example.order.config.AdminAuthService;
import com.example.order.entity.Order;
import com.example.order.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderRepository orderRepository;
    private final AdminAuthService adminAuthService;

    public OrderController(OrderRepository orderRepository, AdminAuthService adminAuthService) {
        this.orderRepository = orderRepository;
        this.adminAuthService = adminAuthService;
    }

    // 管理端：登录（密码 541030），通过后返回 token，后续请求需带 X-Admin-Token
    @PostMapping("/admin/login")
    public ResponseEntity<?> adminLogin(@RequestBody Map<String, String> body) {
        String password = body != null ? body.get("password") : null;
        if (!adminAuthService.checkPassword(password)) {
            return buildError(HttpStatus.UNAUTHORIZED, "密码错误");
        }
        String token = adminAuthService.createToken();
        Map<String, String> result = new HashMap<>();
        result.put("token", token);
        return ResponseEntity.ok(result);
    }

    // 用户端：根据手机号查询订单
    @GetMapping("/orders")
    public Map<String, List<Order>> getOrdersByPhone(@RequestParam("phone") String phone) {
        List<Order> orders = orderRepository.findByPhoneOrderByCreatedAtDesc(phone);
        Map<String, List<Order>> result = new HashMap<>();
        result.put("orders", orders);
        return result;
    }

    // 管理员：获取所有订单
    @GetMapping("/admin/orders")
    public Map<String, List<Order>> getAllOrders() {
        List<Order> orders = orderRepository.findAllByOrderByCreatedAtDesc();
        Map<String, List<Order>> result = new HashMap<>();
        result.put("orders", orders);
        return result;
    }

    // 管理员：按条件检索（时间区间 + 关键字模糊匹配）
    @GetMapping("/admin/orders/search")
    public Map<String, List<Order>> searchOrders(
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "customer", required = false) String customer,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "address", required = false) String address) {

        List<Order> all = orderRepository.findAllByOrderByCreatedAtDesc();

        LocalDateTime start = null;
        LocalDateTime end = null;
        try {
            if (startDate != null && !startDate.isBlank()) {
                start = LocalDate.parse(startDate).atStartOfDay();
            }
            if (endDate != null && !endDate.isBlank()) {
                end = LocalDate.parse(endDate).atTime(LocalTime.MAX);
            }
        } catch (Exception ignored) {
        }

        String customerLower = customer == null ? null : customer.trim().toLowerCase();
        String phoneLower = phone == null ? null : phone.trim().toLowerCase();
        String addressLower = address == null ? null : address.trim().toLowerCase();

        final LocalDateTime startFinal = start;
        final LocalDateTime endFinal = end;
        final String customerLowerFinal = customerLower;
        final String phoneLowerFinal = phoneLower;
        final String addressLowerFinal = addressLower;

        List<Order> filtered = all.stream()
                .filter(o -> {
                    if (startFinal != null && o.getCreatedAt().isBefore(startFinal)) {
                        return false;
                    }
                    if (endFinal != null && o.getCreatedAt().isAfter(endFinal)) {
                        return false;
                    }
                    if (customerLowerFinal != null && !customerLowerFinal.isEmpty()) {
                        String name = o.getCustomerName() == null ? "" : o.getCustomerName();
                        if (!name.toLowerCase().contains(customerLowerFinal)) {
                            return false;
                        }
                    }
                    if (phoneLowerFinal != null && !phoneLowerFinal.isEmpty()) {
                        String p = o.getPhone() == null ? "" : o.getPhone();
                        if (!p.toLowerCase().contains(phoneLowerFinal)) {
                            return false;
                        }
                    }
                    if (addressLowerFinal != null && !addressLowerFinal.isEmpty()) {
                        String addr = o.getAddress() == null ? "" : o.getAddress();
                        if (!addr.toLowerCase().contains(addressLowerFinal)) {
                            return false;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());

        Map<String, List<Order>> result = new HashMap<>();
        result.put("orders", filtered);
        return result;
    }

    // 管理员：新增订单
    @PostMapping("/admin/orders")
    public ResponseEntity<?> createOrder(@RequestBody Order payload) {
        if (isBlank(payload.getCustomerName()) ||
                isBlank(payload.getAddress()) ||
                isBlank(payload.getPhone())) {
            return buildError(HttpStatus.BAD_REQUEST, "缺少必要字段");
        }

        if (payload.getCreatedAt() == null) {
            payload.setCreatedAt(LocalDateTime.now());
        }

        Order saved = orderRepository.save(payload);
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }

    // 管理员：更新订单
    @PutMapping("/admin/orders/{id}")
    public ResponseEntity<?> updateOrder(@PathVariable("id") Long id, @RequestBody Order payload) {
        if (isBlank(payload.getCustomerName()) ||
                isBlank(payload.getAddress()) ||
                isBlank(payload.getPhone())) {
            return buildError(HttpStatus.BAD_REQUEST, "缺少必要字段");
        }

        Optional<Order> optionalOrder = orderRepository.findById(id);
        if (optionalOrder.isEmpty()) {
            return buildError(HttpStatus.NOT_FOUND, "订单不存在");
        }

        Order existing = optionalOrder.get();
        existing.setCustomerName(payload.getCustomerName());
        existing.setAddress(payload.getAddress());
        existing.setPhone(payload.getPhone());
        if (payload.getCreatedAt() != null) {
            existing.setCreatedAt(payload.getCreatedAt());
        }

        Order saved = orderRepository.save(existing);
        return ResponseEntity.ok(saved);
    }

    // 管理员：删除订单
    @DeleteMapping("/admin/orders/{id}")
    public ResponseEntity<?> deleteOrder(@PathVariable("id") Long id) {
        Optional<Order> optionalOrder = orderRepository.findById(id);
        if (optionalOrder.isEmpty()) {
            return buildError(HttpStatus.NOT_FOUND, "订单不存在");
        }
        orderRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private ResponseEntity<Map<String, String>> buildError(HttpStatus status, String message) {
        Map<String, String> body = new HashMap<>();
        body.put("error", message);
        return new ResponseEntity<>(body, status);
    }
}

