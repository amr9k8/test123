package com.zoho.waf.core.event.transfer;

import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.transfer.error.EventTransferException;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JavaLogsTransferAPI implements WAFOrgEventTransferAPI {
   private static final Logger LOGGER = Logger.getLogger(JavaLogsTransferAPI.class.getName());
   private static final String NAME = "JavaLogs";
   private static final Level DEFAULT_LEVEL = Level.INFO;
   private final Level logLevel;

   public JavaLogsTransferAPI() {
      this(DEFAULT_LEVEL);
   }

   public JavaLogsTransferAPI(Level level) {
      this.logLevel = level;
   }

   @Override
   public String getName() {
      return "JavaLogs";
   }

   public Level getLogLevel() {
      return this.logLevel;
   }

   @Override
   public void doPush(WAFOrgEvent event) throws EventTransferException {
      LOGGER.log(this.getLogLevel(), event.getData(FormatFactory.JSON).getOriginal().toString());
   }
}
