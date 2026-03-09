package com.zoho.me.security.alert.bean;

import com.zoho.me.security.alert.common.ec.AlertCommonECData;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public interface ECSecurityAlertDataHandler {
   AlertCommonECData getCommanData();

   boolean allowUserToUpdate(HttpServletRequest var1);

   Properties getProxy();
}
