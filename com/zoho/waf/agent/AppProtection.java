package com.zoho.waf.agent;

import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.GeoFenceProtectionRule;
import com.zoho.waf.api.protection.HSTSAPIProtectionRule;
import com.zoho.waf.api.protection.HttpMethodProtectionRule;
import com.zoho.waf.api.protection.MatrixParamAPIProtectionRule;
import com.zoho.waf.api.protection.RemoteIPProtectionRule;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.api.protection.attack.pathtraversal.PathTraversalProtection;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AppProtection implements DataFormattable {
   private static final Logger LOGGER = Logger.getLogger(AppProtection.class.getName());
   public static final String HSTS_PROTECTION = "HSTS_PROTECTION";
   public static final String PATH_TRAVERSAL_PROTECTION = "PATH_TRAVERSAL_PROTECTION";
   public static final String MATRIX_PARAM_PROTECTION = "MATRIX_PARAM_PROTECTION";
   public static final String METHOD_PROTECTION = "METHOD_PROTECTION";
   public static final String REMOTE_IP_PROTECTION = "REMOTE_IP_PROTECTION";
   public static final String SQL_INJECTION_PROTECTION = "SQL_INJECTION_PROTECTION";
   public static final String SSRF_PROTECTION = "SSRF_PROTECTION";
   public static final String XSS_PROTECTION = "XSS_PROTECTION";
   public static final String OS_COMMAND_INJECTION_PROTECTION = "OS_COMMAND_INJECTION_PROTECTION";
   public static final String CODE_INJECTION_PROTECTION = "CODE_INJECTION_PROTECTION";
   public static final String GEO_FENCE_PROTECTION = "GEO_FENCE_PROTECTION";
   private String hstsProtectionRuleName;
   private HSTSAPIProtectionRule hstsProtectionRule;
   private String matrixParamProtectionRuleName;
   private MatrixParamAPIProtectionRule matrixParamProtectionRule;
   private String methodProtectionRuleName;
   private HttpMethodProtectionRule methodProtectionRule;
   private String remoteIpProtectionRuleName;
   private RemoteIPProtectionRule remoteIpProtectionRule;
   private String pathTraversalProtectionName;
   private PathTraversalProtection pathTraversalProtection;
   private String sqlInjectionProtectionName;
   private HttpAPIAttackProtection sqlInjectionProtection;
   private String ssrfProtectionName;
   private HttpAPIAttackProtection ssrfProtection;
   private String xssProtectionName;
   private HttpAPIAttackProtection xssProtection;
   private String osCommandInjectionProtectionName;
   private HttpAPIAttackProtection osCommandInjectionProtection;
   private String codeInjectionProtectionName;
   private HttpAPIAttackProtection codeInjectionProtection;
   private String geoFenceProtectionRuleName;
   private GeoFenceProtectionRule geoFenceProtection;

   public AppProtection() {
   }

   public AppProtection(WAFApp app, DataFormat data) {
      this.hstsProtectionRuleName = data.getString("HSTS_PROTECTION");
      if (this.hstsProtectionRuleName != null) {
         this.hstsProtectionRule = (HSTSAPIProtectionRule)app.getAppOrDefaultAPIProtectionRule(this.hstsProtectionRuleName);
      } else {
         DataFormat hstsProtectionRuleData = data.getFirstChildAsFormat("HSTS_PROTECTION");
         if (hstsProtectionRuleData != null) {
            try {
               this.hstsProtectionRule = new HSTSAPIProtectionRule(app, hstsProtectionRuleData);
            } catch (APIException | RuleException var10) {
               LOGGER.log(
                  Level.SEVERE, "HSTS Protection Rule initialize failed with exception. Rule: " + hstsProtectionRuleData.getOriginal(), (Throwable)var10
               );
            }
         }
      }

      this.matrixParamProtectionRuleName = data.getString("MATRIX_PARAM_PROTECTION");
      if (this.matrixParamProtectionRuleName != null) {
         this.matrixParamProtectionRule = (MatrixParamAPIProtectionRule)app.getAppOrDefaultAPIProtectionRule(this.matrixParamProtectionRuleName);
      } else {
         DataFormat matrixParamProtectionRuleData = data.getFirstChildAsFormat("MATRIX_PARAM_PROTECTION");
         if (matrixParamProtectionRuleData != null) {
            try {
               this.matrixParamProtectionRule = new MatrixParamAPIProtectionRule(app, matrixParamProtectionRuleData);
            } catch (APIException | RuleException var9) {
               LOGGER.log(
                  Level.SEVERE,
                  "Matrix param Protection Rule initialize failed with exception. Rule: " + matrixParamProtectionRuleData.getOriginal(),
                  (Throwable)var9
               );
            }
         }
      }

      this.methodProtectionRuleName = data.getString("METHOD_PROTECTION");
      if (this.methodProtectionRuleName != null) {
         this.methodProtectionRule = (HttpMethodProtectionRule)app.getAppOrDefaultAPIProtectionRule(this.methodProtectionRuleName);
      } else {
         DataFormat methodProtectionRuleData = data.getFirstChildAsFormat("METHOD_PROTECTION");
         if (methodProtectionRuleData != null) {
            try {
               this.methodProtectionRule = new HttpMethodProtectionRule(app, methodProtectionRuleData);
            } catch (APIException | RuleException var8) {
               LOGGER.log(
                  Level.SEVERE, "Methods Protection Rule initialize failed with exception. Rule: " + methodProtectionRuleData.getOriginal(), (Throwable)var8
               );
            }
         }
      }

      this.remoteIpProtectionRuleName = data.getString("REMOTE_IP_PROTECTION");
      if (this.remoteIpProtectionRuleName != null) {
         this.remoteIpProtectionRule = (RemoteIPProtectionRule)app.getAppOrDefaultAPIProtectionRule(this.remoteIpProtectionRuleName);
      } else {
         DataFormat remoteIpProtectionRuleData = data.getFirstChildAsFormat("REMOTE_IP_PROTECTION");
         if (remoteIpProtectionRuleData != null) {
            try {
               this.remoteIpProtectionRule = new RemoteIPProtectionRule(app, remoteIpProtectionRuleData);
            } catch (APIException | RuleException var7) {
               LOGGER.log(
                  Level.SEVERE,
                  "Remote IP Protection Rule initialize failed with exception. Rule: " + remoteIpProtectionRuleData.getOriginal(),
                  (Throwable)var7
               );
            }
         }
      }

      this.pathTraversalProtectionName = data.getString("PATH_TRAVERSAL_PROTECTION");
      if (this.pathTraversalProtectionName != null) {
         this.pathTraversalProtection = (PathTraversalProtection)app.getAppOrDefaultAPIProtectionRule(this.pathTraversalProtectionName);
      } else {
         DataFormat pathTraversalProtectionData = data.getFirstChildAsFormat("PATH_TRAVERSAL_PROTECTION");
         if (pathTraversalProtectionData != null) {
            try {
               this.pathTraversalProtection = new PathTraversalProtection(app, pathTraversalProtectionData);
            } catch (APIException | RuleException var6) {
               LOGGER.log(
                  Level.SEVERE,
                  "Path traversal Protection Rule initialize failed with exception. Rule: " + pathTraversalProtectionData.getOriginal(),
                  (Throwable)var6
               );
            }
         }
      }

      this.sqlInjectionProtectionName = data.getString("SQL_INJECTION_PROTECTION");
      if (this.sqlInjectionProtectionName != null) {
         this.sqlInjectionProtection = (HttpAPIAttackProtection)app.getAppOrDefaultAPIProtectionRule(this.sqlInjectionProtectionName);
      }

      this.ssrfProtectionName = data.getString("SSRF_PROTECTION");
      if (this.ssrfProtectionName != null) {
         this.ssrfProtection = (HttpAPIAttackProtection)app.getAppOrDefaultAPIProtectionRule(this.ssrfProtectionName);
      }

      this.xssProtectionName = data.getString("XSS_PROTECTION");
      if (this.xssProtectionName != null) {
         this.xssProtection = (HttpAPIAttackProtection)app.getAppOrDefaultAPIProtectionRule(this.xssProtectionName);
      }

      this.osCommandInjectionProtectionName = data.getString("OS_COMMAND_INJECTION_PROTECTION");
      if (this.osCommandInjectionProtectionName != null) {
         this.osCommandInjectionProtection = (HttpAPIAttackProtection)app.getAppOrDefaultAPIProtectionRule(this.osCommandInjectionProtectionName);
      }

      this.codeInjectionProtectionName = data.getString("CODE_INJECTION_PROTECTION");
      if (this.codeInjectionProtectionName != null) {
         this.codeInjectionProtection = (HttpAPIAttackProtection)app.getAppOrDefaultAPIProtectionRule(this.codeInjectionProtectionName);
      }

      this.geoFenceProtectionRuleName = data.getString("GEO_FENCE_PROTECTION");
      if (this.geoFenceProtectionRuleName != null) {
         this.geoFenceProtection = (GeoFenceProtectionRule)app.getAppOrDefaultAPIProtectionRule(this.geoFenceProtectionRuleName);
      } else {
         DataFormat geoFenceProtectionRuleData = data.getFirstChildAsFormat("GEO_FENCE_PROTECTION");
         if (geoFenceProtectionRuleData != null) {
            try {
               this.geoFenceProtection = new GeoFenceProtectionRule(app, geoFenceProtectionRuleData);
            } catch (APIException | RuleException var5) {
               LOGGER.log(
                  Level.SEVERE, "GeoFence Protection Rule initialize failed with exception. Rule: " + geoFenceProtectionRuleData.getOriginal(), (Throwable)var5
               );
            }
         }
      }
   }

   public HSTSAPIProtectionRule getHstsProtectionRule() {
      return this.hstsProtectionRule;
   }

   public MatrixParamAPIProtectionRule getMatrixParamProtectionRule() {
      return this.matrixParamProtectionRule;
   }

   public HttpMethodProtectionRule getMethodProtectionRule() {
      return this.methodProtectionRule;
   }

   public RemoteIPProtectionRule getRemoteIPProtectionRule() {
      return this.remoteIpProtectionRule;
   }

   public PathTraversalProtection getPathTraversalProtection() {
      return this.pathTraversalProtection;
   }

   public HttpAPIAttackProtection getSQLInjectionProtection() {
      return this.sqlInjectionProtection;
   }

   public HttpAPIAttackProtection getSSRFProtection() {
      return this.ssrfProtection;
   }

   public HttpAPIAttackProtection getXSSProtection() {
      return this.xssProtection;
   }

   public HttpAPIAttackProtection getOsCommandInjectionProtection() {
      return this.osCommandInjectionProtection;
   }

   public HttpAPIAttackProtection getCodeInjectionProtection() {
      return this.codeInjectionProtection;
   }

   public GeoFenceProtectionRule getGeoFenceProtectionRule() {
      return this.geoFenceProtection;
   }

   void setHstsProtectionRule(HSTSAPIProtectionRule hstsProtectionRule) {
      this.hstsProtectionRule = hstsProtectionRule;
      if (this.hstsProtectionRule == null) {
         this.hstsProtectionRuleName = null;
      } else {
         this.hstsProtectionRuleName = hstsProtectionRule.getName();
      }
   }

   void setMatrixParamProtectionRule(MatrixParamAPIProtectionRule matrixParamProtectionRule) {
      this.matrixParamProtectionRule = matrixParamProtectionRule;
      if (this.matrixParamProtectionRule == null) {
         this.matrixParamProtectionRuleName = null;
      } else {
         this.matrixParamProtectionRuleName = matrixParamProtectionRule.getName();
      }
   }

   void setMethodProtectionRule(HttpMethodProtectionRule methodProtectionRule) {
      this.methodProtectionRule = methodProtectionRule;
      if (this.methodProtectionRule == null) {
         this.methodProtectionRuleName = null;
      } else {
         this.methodProtectionRuleName = methodProtectionRule.getName();
      }
   }

   void setRemoteIpProtectionRule(RemoteIPProtectionRule remoteIpProtectionRule) {
      this.remoteIpProtectionRule = remoteIpProtectionRule;
      if (this.remoteIpProtectionRule == null) {
         this.remoteIpProtectionRuleName = null;
      } else {
         this.remoteIpProtectionRuleName = remoteIpProtectionRule.getName();
      }
   }

   void setGeoFenceProtection(GeoFenceProtectionRule geoFenceProtection) {
      this.geoFenceProtection = geoFenceProtection;
      if (this.geoFenceProtection == null) {
         this.geoFenceProtectionRuleName = null;
      } else {
         this.geoFenceProtectionRuleName = geoFenceProtection.getName();
      }
   }

   void setPathTraversalProtection(PathTraversalProtection pathTraversalProtection) {
      this.pathTraversalProtection = pathTraversalProtection;
      if (this.pathTraversalProtection == null) {
         this.pathTraversalProtectionName = null;
      } else {
         this.pathTraversalProtectionName = pathTraversalProtection.getName();
      }
   }

   void setSQLInjectionProtection(HttpAPIAttackProtection sqlInjectionProtection) {
      this.sqlInjectionProtection = sqlInjectionProtection;
      if (sqlInjectionProtection == null) {
         this.sqlInjectionProtectionName = null;
      } else {
         this.sqlInjectionProtectionName = sqlInjectionProtection.getName();
      }
   }

   void setSSRFProtection(HttpAPIAttackProtection ssrfInjectionProtection) {
      this.ssrfProtection = ssrfInjectionProtection;
      if (ssrfInjectionProtection == null) {
         this.ssrfProtectionName = null;
      } else {
         this.ssrfProtectionName = ssrfInjectionProtection.getName();
      }
   }

   void setXSSProtection(HttpAPIAttackProtection xssProtection) {
      this.xssProtection = xssProtection;
      if (xssProtection == null) {
         this.xssProtectionName = null;
      } else {
         this.xssProtectionName = xssProtection.getName();
      }
   }

   void setOSCommandInjectionProtection(HttpAPIAttackProtection osCommandInjectionProtection) {
      this.osCommandInjectionProtection = osCommandInjectionProtection;
      if (osCommandInjectionProtection == null) {
         this.osCommandInjectionProtectionName = null;
      } else {
         this.osCommandInjectionProtectionName = osCommandInjectionProtection.getName();
      }
   }

   void setCodeInjectionProtection(HttpAPIAttackProtection rceProtection) {
      this.codeInjectionProtection = rceProtection;
      if (rceProtection == null) {
         this.codeInjectionProtectionName = null;
      } else {
         this.codeInjectionProtectionName = rceProtection.getName();
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.matrixParamProtectionRuleName != null) {
         data.put("MATRIX_PARAM_PROTECTION", this.matrixParamProtectionRuleName);
      } else if (this.matrixParamProtectionRule != null) {
         data.putChildViaFormat("MATRIX_PARAM_PROTECTION", this.matrixParamProtectionRule.getData(formatter));
      }

      if (this.methodProtectionRuleName != null) {
         data.put("METHOD_PROTECTION", this.methodProtectionRuleName);
      } else if (this.methodProtectionRule != null) {
         data.putChildViaFormat("METHOD_PROTECTION", this.methodProtectionRule.getData(formatter));
      }

      if (this.remoteIpProtectionRuleName != null) {
         data.put("REMOTE_IP_PROTECTION", this.remoteIpProtectionRuleName);
      } else if (this.remoteIpProtectionRule != null) {
         data.putChildViaFormat("REMOTE_IP_PROTECTION", this.remoteIpProtectionRule.getData(formatter));
      }

      if (this.pathTraversalProtectionName != null) {
         data.put("PATH_TRAVERSAL_PROTECTION", this.pathTraversalProtectionName);
      } else if (this.pathTraversalProtection != null) {
         data.putChildViaFormat("PATH_TRAVERSAL_PROTECTION", this.pathTraversalProtection.getData(formatter));
      }

      if (this.sqlInjectionProtectionName != null) {
         data.put("SQL_INJECTION_PROTECTION", this.sqlInjectionProtectionName);
      }

      if (this.ssrfProtectionName != null) {
         data.put("SSRF_PROTECTION", this.ssrfProtectionName);
      }

      if (this.xssProtectionName != null) {
         data.put("XSS_PROTECTION", this.xssProtectionName);
      }

      if (this.osCommandInjectionProtectionName != null) {
         data.put("OS_COMMAND_INJECTION_PROTECTION", this.osCommandInjectionProtectionName);
      }

      if (this.codeInjectionProtectionName != null) {
         data.put("CODE_INJECTION_PROTECTION", this.codeInjectionProtectionName);
      }

      if (this.geoFenceProtectionRuleName != null) {
         data.put("GEO_FENCE_PROTECTION", this.geoFenceProtectionRuleName);
      } else if (this.geoFenceProtection != null) {
         data.putChildViaFormat("GEO_FENCE_PROTECTION", this.geoFenceProtection.getData(formatter));
      }

      return data;
   }
}
