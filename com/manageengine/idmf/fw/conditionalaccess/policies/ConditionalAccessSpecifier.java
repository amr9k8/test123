package com.manageengine.idmf.fw.conditionalaccess.policies;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureAnalyzer;
import com.manageengine.idmf.fw.error.IDMException;
import java.io.Serializable;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ConditionalAccessSpecifier implements Serializable {
   private static Logger logger = Logger.getLogger(ConditionalAccessSpecifier.class.getName());
   int featureId;
   String featureName;
   ConditionalAccessPolicy conditionalAccessPolicy;
   ConditionalAccessRequestWrapper parsedRequest;

   public ConditionalAccessSpecifier(int featureId, String featureName, ConditionalAccessPolicy conditionalAccessPolicy) {
      this.conditionalAccessPolicy = conditionalAccessPolicy;
      this.featureId = featureId;
      this.featureName = featureName;
      this.parsedRequest = CAPUtil.getParsedRequest();
   }

   public boolean checkPermission() {
      boolean result = true;

      try {
         result = this.conditionalAccessPolicy.getFeatureHandler(this.featureId).isAllowed();
      } catch (IDMException var7) {
         logger.log(Level.INFO, var7.getMessage());
      } catch (DataAccessException var8) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var8);
      } finally {
         logger.log(Level.INFO, "Permission check for the feature {0} is {1}", new Object[]{this.featureName, result});
      }

      return result;
   }

   public Object getFeatureConfig() {
      Object featureConfig = null;

      try {
         CAPFeatureAnalyzer analyzer = this.conditionalAccessPolicy.getFeatureHandler(this.featureId);
         featureConfig = analyzer.getFeatureConfig();
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var6);
      } finally {
         logger.log(Level.INFO, "Conditional Access Specification for the feature {0} - {1}", new Object[]{this.featureName, featureConfig});
      }

      return featureConfig;
   }

   public ConditionalAccessPolicy getConditionalAccessPolicy() {
      return this.conditionalAccessPolicy;
   }
}
