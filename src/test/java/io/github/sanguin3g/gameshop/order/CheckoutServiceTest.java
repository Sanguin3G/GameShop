package io.github.sanguin3g.gameshop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.sanguin3g.gameshop.account.Account;
import io.github.sanguin3g.gameshop.account.AccountRepository;
import io.github.sanguin3g.gameshop.account.Role;
import io.github.sanguin3g.gameshop.cart.Cart;
import io.github.sanguin3g.gameshop.cart.EmptyCartException;
import io.github.sanguin3g.gameshop.cart.OutOfStockException;
import io.github.sanguin3g.gameshop.catalog.Category;
import io.github.sanguin3g.gameshop.catalog.Product;
import io.github.sanguin3g.gameshop.catalog.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** Plain unit test: no Spring context, no database. The repositories are Mockito mocks. */
@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock
    ProductRepository products;
    @Mock
    AccountRepository accounts;
    @Mock
    OrderRepository orders;
    @InjectMocks
    CheckoutService checkout;

    final Cart cart = new Cart();
    final Account maya = new Account("maya.chen", "hash", Role.CUSTOMER);
    Product witcher;
    Product hades;

    @BeforeEach
    void setUp() {
        Category rpg = new Category("Role-playing", "", 1);
        witcher = product(1L, "The Witcher 3", "39.99", 10, rpg);
        hades = product(2L, "Hades", "24.99", 1, rpg);
    }

    @Test
    void createsOrderWithExactTotal() {
        cart.set(1L, 2);
        cart.set(2L, 1);
        when(products.takeStock(anyLong(), anyInt())).thenReturn(1);
        when(products.findAllById(any())).thenReturn(List.of(witcher, hades));
        when(accounts.findByUsernameIgnoreCase("maya.chen")).thenReturn(Optional.of(maya));
        when(orders.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));

        Order order = checkout.checkout("maya.chen", cart);

        // 2 x 39.99 + 1 x 24.99 = 104.97, exactly (BigDecimal, no floating-point drift)
        assertThat(order.getTotalAmount()).isEqualByComparingTo("104.97");
        assertThat(order.getItemCount()).isEqualTo(3);
        assertThat(order.getAccount()).isSameAs(maya);
        verify(products).takeStock(1L, 2);
        verify(products).takeStock(2L, 1);
    }

    @Test
    void refusesWhenAGameRunsOutAndSavesNothing() {
        cart.set(1L, 1);
        cart.set(2L, 3); // only 1 Hades left
        when(products.takeStock(1L, 1)).thenReturn(1);
        when(products.takeStock(2L, 3)).thenReturn(0);
        when(products.findById(2L)).thenReturn(Optional.of(hades));

        assertThatThrownBy(() -> checkout.checkout("maya.chen", cart))
                .isInstanceOf(OutOfStockException.class)
                .hasMessage("Only 1 left of Hades.");
        // The exception makes @Transactional roll back the stock already taken for game 1.
        verify(orders, never()).save(any());
    }

    @Test
    void refusesAnEmptyCart() {
        assertThatThrownBy(() -> checkout.checkout("maya.chen", cart))
                .isInstanceOf(EmptyCartException.class);
        verify(products, never()).takeStock(anyLong(), anyInt());
    }

    private static Product product(Long id, String name, String price, int stock, Category category) {
        Product p = new Product(name, "https://example.com/" + id + ".jpg", new BigDecimal(price), "",
                category, LocalDate.of(2020, 1, 1), new BigDecimal("4.5"), stock, false, null);
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }
}
