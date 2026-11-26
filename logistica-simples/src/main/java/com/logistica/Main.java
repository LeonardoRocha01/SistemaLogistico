package com.logistica;

import java.sql.Connection;

public class Main {
    public static void main(String[] args) throws Exception{
       try (Connection con = Db.open()){
        Db.init(con);
        System.out.println("Banco conectado e tabela produto pronta.");
       }
    }
}