package com.zoho.cp;

import java.sql.Connection;
import java.sql.SQLException;
import javax.transaction.TransactionManager;

public class MultiTxMgrTxDataSource extends TxDataSource {
   private TransactionManager txManager = new MultiTxMgr();

   public MultiTxMgrTxDataSource(ConnectionPool connPool) {
      super(connPool);
   }

   public TransactionManager getTxManager() throws Exception {
      return this.txManager;
   }

   public Connection getConnection() throws SQLException {
      try {
         if (this.txManager.getStatus() == 6) {
            ConnectionDetail detail = this.getConnDetailFromPool();
            return this.getLogicalConnection(detail, true, this.txManager);
         } else if (this.txManager.getStatus() != 0 && this.txManager.getStatus() != 8) {
            throw new Exception("cannot getConnection when the Txn Status is " + Txn.getStatus(this.txManager.getStatus()));
         } else {
            Txn txn = (Txn)this.txManager.getTransaction();
            ConnectionDetail detail = txn.getEnlistedConnectionDetail(this);
            if (detail == null) {
               detail = this.getConnDetailFromPool();
               txn.enlistConnectionDetail(this, detail);
            }

            return this.getLogicalConnection(detail, false, this.txManager);
         }
      } catch (Exception var3) {
         throw new SQLException(var3.toString() + " Exception occurred during get connection from datasource", var3);
      }
   }

   private MultiTxMgrLogicalConnection getLogicalConnection(ConnectionDetail detail, boolean autoCommit, TransactionManager t) throws Exception {
      MultiTxMgrLogicalConnection logicalConn = new MultiTxMgrLogicalConnection(detail);

      try {
         logicalConn.setAutoCommit(autoCommit);
         logicalConn.setTransactionManager(t);
         return logicalConn;
      } catch (Exception var6) {
         logicalConn.close();
         throw var6;
      }
   }
}
