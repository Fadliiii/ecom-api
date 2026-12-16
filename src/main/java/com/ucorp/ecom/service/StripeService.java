package com.ucorp.ecom.service;

import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.ucorp.ecom.payload.StripePaymentDTO;

public interface StripeService {

    PaymentIntent paymentIntent(StripePaymentDTO stripePaymentDTO) throws StripeException;
}
