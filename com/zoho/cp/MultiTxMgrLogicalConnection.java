package com.zoho.cp;

import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.TransactionManager;

public class MultiTxMgrLogicalConnection extends LogicalConnection {
   private static final Logger LOGGER = Logger.getLogger(LogicalConnection.class.getName());
   private MultiTxMgr txMgr = null;

   public MultiTxMgrLogicalConnection(ConnectionDetail detail) {
      super(detail);
   }

   protected void setTransactionManager(TransactionManager t) {
      this.txMgr = (MultiTxMgr)t;
   }

   public void close() throws SQLException {
      if (!this.isClosed()) {
         try {
            Txn txn = (Txn)this.txMgr.getTransaction();
            if (this.txMgr.getStatus() != 6 && (txn == null || txn.isEnlisted(this.getConnectionDetail()))) {
               this.setClosed();
            } else {
               this.getConnectionDetail().closeAndRemoveChildren();
               this.getConnectionDetail().returnToPool();
               LOGGER.log(Level.FINE, "Logical connection closed and return to the pool");
            }
         } catch (Exception var2) {
            throw new SQLException("Exception occurred during closing logical connection", var2);
         }
      }
   }
}
