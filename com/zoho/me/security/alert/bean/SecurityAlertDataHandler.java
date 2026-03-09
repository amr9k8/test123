package com.zoho.me.security.alert.bean;

import com.zoho.me.security.alert.common.AlertCommonData;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public interface SecurityAlertDataHandler {
   AlertCommonData getCommanData();

   boolean allowUserToUpdate(HttpServletRequest var1);

   Properties getProxy();
}
