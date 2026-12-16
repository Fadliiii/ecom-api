package com.ucorp.ecom.controller;

import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.ucorp.ecom.payload.OrderDTO;
import com.ucorp.ecom.payload.OrderRequestDTO;
import com.ucorp.ecom.payload.StripePaymentDTO;
import com.ucorp.ecom.service.OrderService;
import com.ucorp.ecom.service.StripeService;
import com.ucorp.ecom.util.AuthUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.logging.SocketHandler;

@RestController
@RequestMapping("/api")
public class OrderController {

    @Autowired
    private OrderService orderService;

    @Autowired
    private AuthUtil authUtil;
    @Autowired
    private StripeService stripeService;

    @PostMapping("/order/users/payments/{paymentMethod}")
    public ResponseEntity<OrderDTO> orderProduct(@PathVariable String paymentMethod,
                                                 @RequestBody OrderRequestDTO orderRequestDTO) {

        String emailId = authUtil.loogedInEmail();
        OrderDTO orderDTO = orderService.placeOrder(
                emailId,
                orderRequestDTO.getAddressId(),
                paymentMethod,
                orderRequestDTO.getPgName(),
                orderRequestDTO.getPgPaymentId(),
                orderRequestDTO.getPgStatus(),
                orderRequestDTO.getPgResponseMessage()
        );

        return new  ResponseEntity<>(orderDTO,HttpStatus.CREATED);
    }

    @PostMapping("/order/stripe-client-secret")
    public ResponseEntity<String> createStripeClientSecret(@RequestBody StripePaymentDTO stripePaymentDTO
                                             ) throws StripeException {
//        System.out.println("Stripe payment DTO Received: " + stripePaymentDTO);
        PaymentIntent paymentIntent =
                stripeService.paymentIntent(stripePaymentDTO);
        return  new ResponseEntity<>(paymentIntent.getClientSecret(),HttpStatus.CREATED);
    }

}
