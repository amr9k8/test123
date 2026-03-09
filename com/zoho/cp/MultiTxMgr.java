package com.zoho.cp;

import com.zoho.cp.TxMgr.TxDetail;
import javax.transaction.NotSupportedException;
import javax.transaction.SystemException;

public class MultiTxMgr extends TxMgr {
   public void begin() throws NotSupportedException, SystemException {
      if (this.getStatus() != 6) {
         throw new SystemException("Already associated with a transaction. Cannot begin new transaction");
      } else {
         TxDetail details = this.getThreadLocalDetails();
         details.txn = new MultiTxMgrTxn(details.transactionTimeout, this);
         TxnTimeOutImpl.register(details.txn);
      }
   }
}
