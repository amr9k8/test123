package com.zoho.security.apiimpact;

import javax.servlet.http.HttpServletRequest;

public abstract class APIImpactProvider {
   public abstract APIImpact getAPIImpact(HttpServletRequest var1);
}
