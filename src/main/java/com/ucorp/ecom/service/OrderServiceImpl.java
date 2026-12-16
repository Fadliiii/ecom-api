package com.ucorp.ecom.service;

import com.ucorp.ecom.exceptions.APIException;
import com.ucorp.ecom.exceptions.ResourceNotFoundException;
import com.ucorp.ecom.model.*;
import com.ucorp.ecom.payload.OrderDTO;
import com.ucorp.ecom.payload.OrderItemDTO;
import com.ucorp.ecom.repository.*;
import jakarta.transaction.Transactional;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class OrderServiceImpl implements OrderService {

    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private CartRepository cartRepository;
    @Autowired
    private AddressRepository addressRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private OrderItemRepository orderItemRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CartService cartService;
    @Autowired
    private ModelMapper modelMapper;

    @Override
    @Transactional()
    public OrderDTO placeOrder(String emailId, Long addressId, String paymentMethod, String pgName, String pgPaymentId, String pgStatus, String pgResponseMessage) {
        //Getting User Cart
        Cart cart = cartRepository.findCartByEmail(emailId);
            if (cart == null) {
                throw new ResourceNotFoundException("Cart","Email",emailId);
            }
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address","Address",addressId));
        //Create new Order with payment info

        Order order = new Order();
        order.setEmail(emailId);
        order.setOrderDate(LocalDate.now());
        order.setTotalAmount(cart.getTotalPrice());
        order.setOrderStatus("Order Accepted !");
        order.setAddress(address);

        Payment payment = new Payment(paymentMethod,pgPaymentId,pgStatus,pgResponseMessage,pgName);
        payment.setOrder(order);
        payment = paymentRepository.save(payment);
        order.setPayment(payment);

        Order savedOrder = orderRepository.save(order);
        //Get items from the cart into order items
        List<CartItem> cartItems = cart.getCartItem();
        if (cartItems == null || cartItems.isEmpty() ) {
            throw  new APIException("Cart is empty");
        }
        List<OrderItem> orderItems = new ArrayList<>();
        for (CartItem cartItem : cartItems) {
            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(cartItem.getProduct());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setDiscount(cartItem.getDiscount());
            orderItem.setOrderedProductPrice(cartItem.getProductPrice());
            orderItem.setOrder(savedOrder);
            orderItems.add(orderItem);
        }
        orderItems = orderItemRepository.saveAll(orderItems);

        //Update product stock
           new ArrayList<>(cart.getCartItem()).forEach(item ->{
                int orderedQuantity = item.getQuantity();
                Product product = item.getProduct();

                //check quantity no -
               if(product.getQuantity() < orderedQuantity) {
                   throw new APIException("stock product" + product.getProductName()+" not enough. stock product = " + product.getQuantity()) ;
               }
                product.setQuantity(product.getQuantity() - orderedQuantity);
                productRepository.save(product);

                //Clear the cart
                cartService.deleteProductFromCart(cart.getCartId(),item.getProduct().getProductId());
            });

        // send Back the order summary
        OrderDTO orderDTO = modelMapper.map(order, OrderDTO.class);
        orderItems.forEach(items ->
                orderDTO.getOrderItems().add(
                        modelMapper.map(items, OrderItemDTO.class)
                ));
        orderDTO.setAddressId(addressId);
        return orderDTO;
    }
}
