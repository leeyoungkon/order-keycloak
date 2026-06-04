package com.example.order.controller;

import com.example.order.client.DeliveryClient;
import com.example.order.client.PaymentClient;
import com.example.order.client.StockClient;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import org.springframework.http.HttpHeaders;

@Controller
public class OrderController {

    private final StockClient stockClient;
    private final PaymentClient paymentClient;
    private final DeliveryClient deliveryClient;
    private final WebClient webClient;
    private final String stockServiceUrl;
    private final String paymentServiceUrl;
    private final String deliveryServiceUrl;
    

    public OrderController(
            StockClient stockClient,
            PaymentClient paymentClient,
            DeliveryClient deliveryClient,
            WebClient.Builder webClientBuilder,
            @Value("${services.stock.url}") String stockServiceUrl,
            @Value("${services.payment.url}") String paymentServiceUrl,
            @Value("${services.delivery.url}") String deliveryServiceUrl
    ) {
        this.stockClient = stockClient;
        this.paymentClient = paymentClient;
        this.deliveryClient = deliveryClient;
        this.webClient = webClientBuilder.build();
        this.stockServiceUrl = stockServiceUrl;
        this.paymentServiceUrl = paymentServiceUrl;
        this.deliveryServiceUrl = deliveryServiceUrl;
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/order";
    }

    @GetMapping("/order")
    public String order(Model model) {
        long start = System.nanoTime();

        String stock = stockClient.stock();
        String payment = paymentClient.payment();
        String delivery = deliveryClient.delivery();

        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        model.addAttribute("results", List.of(stock, payment, delivery));
        model.addAttribute("elapsedMs", elapsedMs);

        return "index";
    }


@GetMapping("/flux")
public String flux(
        Model model,
        @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization
) {
    long start = System.nanoTime();

    List<String> results = Mono.zip(
        callStep(new StepRequest(stockServiceUrl, "/stock"), authorization),
        callStep(new StepRequest(paymentServiceUrl, "/payment"), authorization),
            callStep(new StepRequest(deliveryServiceUrl, "/delivery"), authorization)
    ).map(tuple -> List.of(tuple.getT1(), tuple.getT2(), tuple.getT3()))
     .block();

    long elapsedMs = (System.nanoTime() - start) / 1_000_000;

    model.addAttribute("results", results);
    model.addAttribute("elapsedMs", elapsedMs);

    return "index";
}

  
    private String combineUrl(String baseUrl, String path) {
        if (baseUrl.endsWith("/")) {
            return baseUrl.substring(0, baseUrl.length() - 1) + path;
        }
        return baseUrl + path;
    }

private Mono<String> callStep(StepRequest step, String authorization) {
    WebClient.RequestHeadersSpec<?> request = webClient.get()
            .uri(step.baseUrl() + step.path());

    if (authorization != null && !authorization.isBlank()) {
        request = request.header(HttpHeaders.AUTHORIZATION, authorization);
    }

    return request.retrieve()
            .bodyToMono(String.class);
}

    private record StepRequest(String baseUrl, String path) {}


}
