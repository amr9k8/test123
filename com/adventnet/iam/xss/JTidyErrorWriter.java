package com.adventnet.iam.xss;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityUtil;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.tidy.TidyMessage;
import org.w3c.tidy.TidyMessageListener;

public class JTidyErrorWriter extends PrintWriter implements TidyMessageListener {
   public static final Logger LOGGER = Logger.getLogger(JTidyErrorWriter.class.getName());
   JTidyXSSFilter jtidyXssFilter = null;
   List<Integer> criticalParserErrorCodes = null;

   public JTidyErrorWriter(OutputStream os, boolean autoflush, JTidyXSSFilter jtidyXssFilter, String criticalParserErrorCodesStr) {
      super(os, autoflush);
      this.jtidyXssFilter = jtidyXssFilter;
      this.criticalParserErrorCodes = parseStringAsIntegerList(criticalParserErrorCodesStr);
   }

   @Override
   public void println(String s) {
   }

   public void messageReceived(TidyMessage message) {
      if (this.criticalParserErrorCodes.contains(message.getErrorCode())) {
         LOGGER.log(Level.WARNING, "CRITICAL PARSER ERROR_CODE  - {0} : MESSAGE - {1} ", new Object[]{message.getErrorCode(), message.getMessage()});
         this.jtidyXssFilter.SET_ALTERED();
      }
   }

   public static List<Integer> parseStringAsIntegerList(String listStr) throws IAMSecurityException {
      if (SecurityUtil.isValid(listStr)) {
         String[] tmpVals = listStr.split(",");
         if (tmpVals != null && tmpVals.length > 0) {
            List<Integer> intList = new ArrayList<>();

            for (String val : tmpVals) {
               try {
                  Integer intVal = Integer.parseInt(val);
                  intList.add(intVal);
               } catch (NumberFormatException var8) {
                  LOGGER.log(Level.WARNING, var8.getMessage());
                  throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
               }
            }

            if (intList.size() > 0) {
               return intList;
            }
         }
      }

      throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
   }
}
