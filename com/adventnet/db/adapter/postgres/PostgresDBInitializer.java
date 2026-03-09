package com.adventnet.db.adapter.postgres;

import java.io.IOException;
import java.net.ConnectException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class PostgresDBInitializer extends DefaultPostgresDBInitializer {
   private static final Logger OUT = Logger.getLogger(PostgresDBInitializer.class.getName());

   @Override
   public boolean startDBServer(int port, String host, String userName, String password) throws IOException {
      OUT.info("Going to start DB server using startDB script");
      List commandList = new ArrayList();
      commandList.add(String.valueOf(port));
      int size = commandList.size();
      String[] startBatchFileArgs = commandList.toArray(new String[size]);
      this.startDBServer(startBatchFileArgs);
      this.isDaemonStarted = this.isServerStarted(port, host, userName);
      if (!this.isDaemonStarted) {
         throw new ConnectException("Trying to start PostgresSQL server failed ");
      } else {
         return this.isDaemonStarted;
      }
   }

   @Override
   public void stopDBServer(int port, String host, String userName, String password) throws IOException {
      OUT.info("Going to stop DB server using startDB script");
      if (this.isDaemonStarted) {
         List commandList = new ArrayList();
         commandList.add(String.valueOf(port));
         int size = commandList.size();
         String[] stopBatchFileArgs = commandList.toArray(new String[size]);
         this.stopDBServer(stopBatchFileArgs);
      }
   }
}
