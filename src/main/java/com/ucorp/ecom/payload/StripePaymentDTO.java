package com.ucorp.ecom.payload;

import com.ucorp.ecom.model.Address;
import lombok.Data;

import java.util.Map;

@Data
public class StripePaymentDTO {
    private Long amount;
    private String currency;
    private String email;
    private String name;
    private Address address;
    private String description;
    Map<String,String> metadata;
}
