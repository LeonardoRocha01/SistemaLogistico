package com.logistica;

import java.sql.Connection;
import java.util.Scanner;

public class Main {
    private static final Scanner in = new Scanner(System.in);

    public static void main(String[] args) throws Exception {
        try (Connection con = Db.open()) {
            Db.init(con);
            Estoque estoque = new Estoque(con);

            while (true) {
                System.out.println("\n===== MINI LOGÍSTICA =====");
                System.out.println("1 Cadastrar produto");
                System.out.println("2 Listar produtos");
                System.out.println("3 Entrada de produto");
                System.out.println("4 Consultar estoque");
                System.out.println("5 Ver lotes de um produto");
                System.out.println("0 Sair");

                if (!in.hasNextLine()) break;
                String op = ask("Opção");
                if (op.equals("0")) break;

                try {
                    switch (op) {
                        case "1" -> {
                            String sku = ask("SKU");
                            String nome = ask("Nome");
                            int minimo = Integer.parseInt(ask("Estoque mínimo"));
                            estoque.cadastrarProduto(sku, nome, minimo);
                            System.out.println("Produto cadastrado.");
                        }
                        case "2" -> {
                            System.out.printf("%-12s %-30s %6s%n", "SKU", "Produto", "Mín");
                            for (Produto p : estoque.listarProdutos()) {
                                System.out.printf("%-12s %-30s %6d%n", p.sku(), p.nome(), p.minimo());
                            }
                        }
                        case "3" -> {
                            String sku = ask("SKU");
                            String lote = ask("Lote");
                            String v = ask("Validade (AAAA-MM-DD ou vazio)");
                            LocalDate validade = v.isBlank() ? null : LocalDate.parse(v);
                            int qtd = Integer.parseInt(ask("Quantidade"));
                            String local = ask("Local");
                            estoque.entrada(sku, lote, validade, qtd, local, "Manual");
                            System.out.println("Entrada registrada.");
                        }
                        case "4" -> {
                            System.out.printf("%-12s %-30s %6s %6s%n", "SKU", "Produto", "Qtd", "Mín");
                            for (Estoque.Linha l : estoque.listarEstoque()) {
                                String alerta = l.qtd() <= l.minimo() ? " (repor!)" : "";
                                System.out.printf("%-12s %-30s %6d %6d%s%n", l.sku(), l.nome(), l.qtd(), l.minimo(), alerta);
                            }
                        }
                        default -> System.out.println("Opção inválida.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Erro: digite um número válido.");
                } catch (Exception e) {
                    System.out.println("Erro: " + e.getMessage());
                }
            }
        }
    }

    private static String ask(String rotulo) {
        System.out.print(rotulo + ": ");
        return in.nextLine().trim();
    }
}