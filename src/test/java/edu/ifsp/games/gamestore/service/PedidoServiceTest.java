package edu.ifsp.games.gamestore.service;

import edu.ifsp.games.gamestore.exception.RegraNegocioException;
import edu.ifsp.games.gamestore.model.ItemPedido;
import edu.ifsp.games.gamestore.model.Pedido;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PedidoServiceTest {

    private final PedidoService pedidoService = new PedidoService();

    @Test
    @DisplayName("Deve lançar RegraNegocioException quando o pedido for nulo")
    void deveLancarExcecaoQuandoPedidoForNulo() {
        RegraNegocioException exception = assertThrows(
                RegraNegocioException.class,
                () -> pedidoService.finalizarCompra(null)
        );

        assertEquals("O carrinho está vazio", exception.getMessage());
    }

    @Test
    @DisplayName("Deve lançar RegraNegocioException quando a lista de itens estiver vazia")
    void deveLancarExcecaoQuandoCarrinhoEstiverVazio() {
        Pedido pedido = new Pedido();
        pedido.setValorCompra(new BigDecimal("100.00"));

        RegraNegocioException exception = assertThrows(
                RegraNegocioException.class,
                () -> pedidoService.finalizarCompra(pedido)
        );

        assertEquals("O carrinho está vazio", exception.getMessage());
    }

    @Test
    @DisplayName("Deve lançar RegraNegocioException quando o valor da compra for nulo")
    void deveLancarExcecaoQuandoValorCompraForNulo() {
        Pedido pedido = new Pedido();
        pedido.getItens().add(new ItemPedido());
        pedido.setValorCompra(null);

        RegraNegocioException exception = assertThrows(
                RegraNegocioException.class,
                () -> pedidoService.finalizarCompra(pedido)
        );

        assertEquals("Valor inválido.", exception.getMessage());
    }

    @Test
    @DisplayName("Deve lançar RegraNegocioException quando o valor da compra for zero ou negativo")
    void deveLancarExcecaoQuandoValorCompraForZeroOuNegativo() {
        Pedido pedidoZero = new Pedido();
        pedidoZero.getItens().add(new ItemPedido());
        pedidoZero.setValorCompra(BigDecimal.ZERO);

        RegraNegocioException exZero = assertThrows(
                RegraNegocioException.class,
                () -> pedidoService.finalizarCompra(pedidoZero)
        );
        assertEquals("Valor inválido.", exZero.getMessage());

        Pedido pedidoNegativo = new Pedido();
        pedidoNegativo.getItens().add(new ItemPedido());
        pedidoNegativo.setValorCompra(new BigDecimal("-10.00"));

        RegraNegocioException exNegativo = assertThrows(
                RegraNegocioException.class,
                () -> pedidoService.finalizarCompra(pedidoNegativo)
        );
        assertEquals("Valor inválido.", exNegativo.getMessage());
    }
}
