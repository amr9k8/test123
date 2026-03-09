package com.adventnet.authentication.saml;

import com.adventnet.authentication.saml.settings.SamlSettings;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public interface SamlAuthHandler {
   boolean isSamlEnabled(HttpServletRequest var1) throws Exception;

   SamlSettings getSamlSettings(HttpServletRequest var1) throws Exception;

   Properties getSPSettings(HttpServletRequest var1) throws Exception;
}
