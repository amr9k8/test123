package com.manageengine.ads.fw.sms;

import java.util.Properties;

public interface SMSProvider {
   void setSMSProperties(Properties var1, Properties var2);

   void sendSMS();

   String getDeliveryStatus();

   Boolean isMsgSent();
}
