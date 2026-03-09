package com.adventnet.persistence.fos;

import java.util.logging.Level;
import java.util.logging.Logger;

/** @deprecated */
public class DefaultErrorHandler implements FOSErrorHandler {
   private static final Logger OUT = Logger.getLogger(DefaultErrorHandler.class.getName());

   @Override
   public void handleError(FOSException exp) {
      OUT.log(Level.SEVERE, "ERROR CODE: [ {0} ] DESC [ {1} ]", new Object[]{exp.getErrCode(), exp.getErrDesc()});
      exp.printStackTrace();
      if (exp.getErrCode() > 1000) {
         throw new RuntimeException(exp);
      }
   }

   @Override
   public void handleReplicationError(int exitCode, String dirName, String message, boolean onTakeOver) {
      OUT.log(Level.SEVERE, "Replication Exit code:[ {0} ] dir name:[ {1} ] message:[ {2} ]", new Object[]{exitCode, dirName, message});
      if (exitCode == 16 && onTakeOver) {
         throw new RuntimeException("Error in replication directory" + dirName);
      }
   }
}
