package com.adventnet.rss.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Vector;

public class DBAdaptor {
   Connection connection;
   Statement statement;
   ResultSet resultSet;
   String[] columnNames = new String[0];
   Vector rows;
   ResultSetMetaData metaData;
   String url = null;
   String driverName = null;
   String userName = null;
   String password = null;
   String sqlquery = "";

   public DBAdaptor(String url, String driver, String userName, String password) {
      this.url = url;
      this.driverName = driver;
      this.userName = userName;
      this.password = password;
   }

   public DBAdaptor(Connection connection) {
      this.connection = connection;
   }

   public Connection getConnection() throws SQLException {
      if (this.connection != null) {
         return this.connection;
      } else {
         try {
            Class.forName(this.driverName);
         } catch (ClassNotFoundException var3) {
            var3.printStackTrace();
         }

         try {
            if (this.userName != null && this.password != null) {
               this.connection = DriverManager.getConnection(this.url, this.userName, this.password);
            } else {
               this.connection = DriverManager.getConnection(this.url);
            }

            this.statement = this.connection.createStatement();
         } catch (SQLException var4) {
            throw var4;
         } catch (Exception var5) {
            var5.printStackTrace();
         }

         return this.connection;
      }
   }

   public void executeQuery(String query) throws SQLException {
      int numberOfColumns = 0;
      this.sqlquery = query;

      try {
         this.connection = this.getConnection();
         if (this.connection != null) {
            this.statement = this.connection.createStatement();
            this.statement.execute(query);
            this.resultSet = this.statement.getResultSet();
            if (this.resultSet != null) {
               this.metaData = this.resultSet.getMetaData();
               numberOfColumns = this.metaData.getColumnCount();
               this.columnNames = new String[numberOfColumns];

               for (int column = 0; column < numberOfColumns; column++) {
                  this.columnNames[column] = this.metaData.getColumnLabel(column + 1);
               }

               this.rows = new Vector();

               while (this.resultSet.next()) {
                  Vector newRow = new Vector();

                  for (int i = 1; i <= this.columnNames.length; i++) {
                     Object obj = this.resultSet.getObject(i);
                     newRow.addElement(obj);
                  }

                  this.rows.addElement(newRow);
               }

               this.resultSet.close();
               this.statement.close();
            }
         }
      } catch (SQLException var7) {
         System.out.println("The resultSet and Statement are not closed properly " + var7.getMessage());
         throw var7;
      }
   }

   public void releaseConnection() throws SQLException {
      try {
         if (this.connection != null) {
            this.connection.close();
         }
      } catch (SQLException var2) {
         System.out.println("The connection is not closed properly " + var2.getMessage());
         throw var2;
      }
   }

   public Vector getRows() {
      return this.rows;
   }
}
