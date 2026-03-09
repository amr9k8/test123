package com.manageengine.ads.fw.common.exception;

import java.util.logging.Level;

public interface ADSErrorInterface {
   int UNPROCESSABLE_CONTENT = 422;
   int TOO_MANY_REQUESTS = 429;

   int getStatus();

   String getCode();

   String getTitle();

   Level getLoggingLevel();
}
