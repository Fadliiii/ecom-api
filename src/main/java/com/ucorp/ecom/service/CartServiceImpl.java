package com.ucorp.ecom.service;

import com.ucorp.ecom.exceptions.APIException;
import com.ucorp.ecom.exceptions.ResourceNotFoundException;
import com.ucorp.ecom.model.Cart;
import com.ucorp.ecom.model.CartItem;
import com.ucorp.ecom.model.Product;
import com.ucorp.ecom.payload.CartDTO;
import com.ucorp.ecom.payload.CartItemDTO;
import com.ucorp.ecom.payload.ProductDTO;
import com.ucorp.ecom.repository.CartItemRepository;
import com.ucorp.ecom.repository.CartRepository;
import com.ucorp.ecom.repository.ProductRepository;
import com.ucorp.ecom.repository.UserRepository;
import com.ucorp.ecom.util.AuthUtil;
import jakarta.transaction.Transactional;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class CartServiceImpl implements CartService{

    @Autowired
    CartRepository cartRepository;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    CartItemRepository cartItemRepository;

    @Autowired
    ModelMapper modelMapper;

    @Autowired
    private AuthUtil authUtil;
    @Autowired
    private UserRepository userRepository;

    @Override
    public CartDTO addProductToCart(Long productId, Integer quantity) {
        //Find existing cart or create one
        Cart cart = createCart();

        //Retrive Product Details
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product","productId",productId));

        //Perform Validations
        CartItem cartItem = cartItemRepository.findCartItemByProductIdAndCartId(
                cart.getCartId(),
                productId
        );
        if (cartItem != null) {
            throw new APIException("product"+product.getProductName()+" already exists");
        }
        if (product.getQuantity() == 0) {
            throw new APIException(product.getProductName()+" is not available");
        }
        if (product.getQuantity() < quantity) {
            throw new APIException("Please, make an order of the " + product.getProductName()+
                    "less than or equal to " + product.getQuantity()+".");
        }

        //Create CartItem
        CartItem newCartItem = new CartItem();
        newCartItem.setProduct(product);
        newCartItem.setCart(cart);
        newCartItem.setQuantity(quantity);
        newCartItem.setDiscount(product.getDiscount());
        newCartItem.setProductPrice(product.getSpecialPrice());


        // Save CartItem
        cartItemRepository.save(newCartItem);

        product.setQuantity(product.getQuantity());
        cart.getCartItem().add(newCartItem);

        cart.setTotalPrice(cart.getTotalPrice() + (product.getSpecialPrice() * quantity));

        //return updated cart
        cartRepository.save(cart);

        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);

        List<CartItem>cartItems = cart.getCartItem();
        Stream<ProductDTO> productDTOStream = cartItems.stream()
                .map(item-> {
                    ProductDTO map = modelMapper.map(item.getProduct(), ProductDTO.class);
                    map.setQuantity(item.getQuantity());
                    return map;
                });
        cartDTO.setProducts(productDTOStream.collect(Collectors.toList()));

        return cartDTO;
    }

    @Override
    public List<CartDTO> getAllCarts() {
        List<Cart>carts = cartRepository.findAll();

        if (carts.isEmpty()) {
            throw new APIException("No carts exist");
        }
        List<CartDTO>cartDTOS = carts.stream()
                .map(cart -> {
                    CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);
//                    cart.getCartItem().forEach(c -> c.getProduct().setQuantity(c.getQuantity()));

                    List<ProductDTO> products = cart.getCartItem()
                            .stream()
                            .map(cartItem->{
                                ProductDTO productDTO = modelMapper.map(cartItem.getProduct(), ProductDTO.class);
                                productDTO.setQuantity(cartItem.getQuantity());
                                return productDTO;
                            }).toList();

                    cartDTO.setProducts(products);
                return cartDTO;
                }).toList();
        return cartDTOS;
    }

    @Override
    public CartDTO getCart(String emailId, Long cartId) {
        Cart cart = cartRepository.findCartByEmailAndCartId(emailId,cartId);
        if (cart == null) {
            throw new ResourceNotFoundException("Cart","cartId",cartId);
        }
        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);

        cart.getCartItem().forEach(c ->
                c.getProduct().setQuantity(c.getQuantity()));

        List<ProductDTO> products = cart.getCartItem().stream()
                .map(p-> modelMapper.map(p.getProduct(),ProductDTO.class)).toList();
        cartDTO.setProducts(products);
        return cartDTO;
    }

    @Transactional
    @Override
    public CartDTO updateProductQuantityInCart(Long productId, Integer quantity) {
        String emailId = authUtil.loogedInEmail();
        Cart userCart = cartRepository.findCartByEmail(emailId);
        Long cartId = userCart.getCartId();

        Cart cart = cartRepository.findById(cartId).orElseThrow(
                () -> new ResourceNotFoundException("Cart","cartId",cartId)
        );

        Product product = productRepository.findById(productId).orElseThrow(
                () -> new ResourceNotFoundException("Product","productId",productId)
        );

        if (product.getQuantity() == 0) {
            throw new APIException(product.getProductName()+" is not available");
        }
        if (product.getQuantity() < quantity) {
            throw new APIException("Please, make an order of the " + product.getProductName()+
                    "less than or equal to " + product.getQuantity()+".");
        }

        CartItem cartItem = cartItemRepository.findCartItemByProductIdAndCartId(cartId,productId);
        if (cartItem == null) {
            throw new APIException("product"+product.getProductName()+" already exists");
        }

        //calculate new quantity
        int newQuantity = cartItem.getQuantity() + quantity;

        if (newQuantity < 0) {
            throw new APIException("The resulting quantity cannot be negative");
        }

        if (newQuantity == 0){
            deleteProductFromCart(cartId,productId);
        }else {
            cartItem.setProductPrice(product.getSpecialPrice());
            cartItem.setQuantity(cartItem.getQuantity() + quantity);
            cartItem.setDiscount(product.getDiscount());
            cart.setTotalPrice(cart.getTotalPrice() + (cartItem.getProductPrice() * quantity));
            cartItemRepository.save(cartItem);
            cartRepository.save(cart);

        }

//        CartItem updatedItem = cartItemRepository.save(cartItem);
//
//        if (updatedItem.getQuantity() == 0){
//            cartItemRepository.deleteById(updatedItem.getCartItemId());
//        }

        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);
        List<CartItem>cartItems = cart.getCartItem();
        Stream<ProductDTO> productStream = cartItems.stream().map(item ->{
            ProductDTO prd = modelMapper.map(item.getProduct(),ProductDTO.class);
            prd.setQuantity(item.getQuantity());
            return prd;
        });
        cartDTO.setProducts(productStream.collect(Collectors.toList()));
        return cartDTO;
    }

    @Transactional
    @Override
    public String deleteProductFromCart(Long cartId, Long productId) {
      Cart cart  = cartRepository.findById(cartId).orElseThrow(
              () -> new ResourceNotFoundException("Cart","cartId",cartId)
      );
      CartItem cartItem = cartItemRepository.findCartItemByProductIdAndCartId(productId,cartId);
        cart.getCartItem().remove(cartItem);
      if (cartItem == null) {
          throw new ResourceNotFoundException("Product","product",productId);
      }

      cart.setTotalPrice(cart.getTotalPrice() -
              cartItem.getProductPrice() * cartItem.getQuantity());
      cartItemRepository.deleteCartItemByProductIdAndCartId(productId,cartId);
        // 5. Rekalkulasi Total Price (Cegah bug total price tersisa/menggantung)
        if (cart.getCartItem().isEmpty()) {
            cart.setTotalPrice(0.0);
        } else {
            double newTotalPrice = cart.getCartItem().stream()
                    .mapToDouble(item -> item.getProductPrice() * item.getQuantity())
                    .sum();
            cart.setTotalPrice(newTotalPrice);
        }

        cartRepository.save(cart);

      return "Product "+ cartItem.getProduct().getProductName()+" has been remove from the cart";
    }

    @Override
    public void updateProductInCarts(Long cartId, Long productId) {
        //Validation check cartId And Produt id Exist
        Cart cart = cartRepository.findById(cartId).orElseThrow(
                () -> new ResourceNotFoundException("Cart","cartId",cartId)
        );

        Product product = productRepository.findById(productId).orElseThrow(
                () -> new ResourceNotFoundException("Product","productId",productId)
        );

        CartItem cartItem =cartItemRepository.findCartItemByProductIdAndCartId(cartId,productId);
        if (cartItem == null) {
            throw new APIException("Product "+product.getProductName()+ " not available in the cart !!!");
        }

        double cartPrice = cart.getTotalPrice() -
                (cartItem.getProductPrice() * cartItem.getQuantity());

        cartItem.setProductPrice(product.getSpecialPrice());

        cart.setTotalPrice(cartPrice +
                (cartItem.getProductPrice() * cartItem.getQuantity()));
       cartItem = cartItemRepository.save(cartItem);
       cartRepository.save(cart);
    }

    @Transactional
    @Override
    public String createOrUpdateWithItems(List<CartItemDTO> cartItemDTOS) {
        String emailId = authUtil.loogedInEmail();

        //check if an existing cart is avalaible or create new one
        Cart existingCart = cartRepository.findCartByEmail(emailId);
        if (existingCart == null) {
            existingCart = new Cart();
            existingCart.setTotalPrice(0.00);
            existingCart.setUser(authUtil.loogedInUser());
            existingCart = cartRepository.save(existingCart);

        }else {
            //clear all current items in the existing cart
            cartItemRepository.deleteAllByCartId(existingCart.getCartId());
        }

        Double totalPrice = 0.0;
        //process each item in the request to add to the cart
        for (CartItemDTO cartItemDTO: cartItemDTOS){
            Long productId = cartItemDTO.getProductId();
            Integer quantity = cartItemDTO.getQuantity();

            //find product by ID
            Product product = productRepository.findById(productId)
                    .orElseThrow(()-> new ResourceNotFoundException("Product","productId",productId));
            // DIRECTLY UPDATED product stok and total price
            product.setQuantity(product.getQuantity()-quantity);
            totalPrice += product.getSpecialPrice()*quantity;
            //Create and save cart item
            CartItem cartItem = new CartItem();
            cartItem.setProduct(product);
            cartItem.setCart(existingCart);
            cartItem.setQuantity(quantity);
            cartItem.setProductPrice(product.getSpecialPrice());
            cartItem.setDiscount(product.getDiscount());
            cartItemRepository.save(cartItem);
        }

        //Update the carts total price and save
        existingCart.setTotalPrice(totalPrice);
        cartRepository.save(existingCart);
        return "Cart create/update with new items successfully";
    }

    private Cart createCart() {
        Cart userCart = cartRepository.findCartByEmail((authUtil.loogedInEmail()));
        if (userCart != null) {
            return userCart;
        }

        Cart cart = new Cart();
        cart.setTotalPrice(0.00);
        cart.setUser(authUtil.loogedInUser());
        Cart newCart = cartRepository.save(cart);
        return newCart;
    }
}
