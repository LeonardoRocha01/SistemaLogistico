package com.logistica;

import java.sql.Connection;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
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
                System.out.println("6 Saída de estoque (FEFO)");
                System.out.println("7  últimas movimentações");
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

                        case "5" -> {
                            String sku = ask("SKU");
                            System.out.printf("%-12s %-12s %6s %s%n", "Lote", "Validade", "Qtd", "local");
                            for (Estoque.LoteInfo l : estoque.listarLotes(sku)) {
                                String validade = l.validade() == null ? "sem validade" : l.validade().toString();
                                System.out.printf("%-12s %-12s %-6d %s%n", l.codigo(), validade, l.qtd(), l.local());
                            }
                        }
                        case "6" -> {
                            String sku = ask("SKU");
                            int qtd = Integer.parseInt(ask("Quantidade"));
                            List<Estoque.Retirada> retiradas = estoque.saida(sku, qtd, "Manual");
                            System.out.println("Separe:");
                            for (Estoque.Retirada r : retiradas) {
                                System.out.printf(" %d un do lote %s (local %s)%n", r.qtd(), r.lote(), r.local());
                            }
                        }
                        case "7" -> {
                            for (String linha : estoque.ultimasMovimentacoes(20)) {
                                System.out.println(linha);
                            }
                        }
                        default -> System.out.println("Opção inválida.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Erro: digite um número válido.");
                    } catch (DateTimeParseException e) {
                    System.out.println("Erro: data inválida, use AAAA-MM-DD (ex.: 2027-01-20).");
                } catch (Exception e) {
                    System.out.println("Erro: " + e.getMessage());
                    if (e.getCause() != null)
                        System.out.println("Causa: " + e.getCause().getMessage());
                }
            }
        }
    }

    private static String ask(String rotulo) {
        System.out.print(rotulo + ": ");
        return in.nextLine().trim();
    }
}