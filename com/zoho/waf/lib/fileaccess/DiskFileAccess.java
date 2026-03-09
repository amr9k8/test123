package com.zoho.waf.lib.fileaccess;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.resource.DiskFileResource;
import com.zoho.waf.agent.resource.protection.ResourceAttackProtection;
import com.zoho.waf.agent.resource.protection.pathtraversal.PathTraversalProtector;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.api.resourceaccess.DiskFileResourceAccess;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.type.DiskFileItem;
import com.zoho.waf.core.type.def.DiskFileDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.lib.ResourceAccess;
import com.zoho.waf.lib.error.CallErrorCode;
import com.zoho.waf.lib.error.ResourceAccessException;
import java.io.File;
import java.io.IOException;

public class DiskFileAccess extends ResourceAccess<String, String> {
   private final File file;
   private final DiskFileDefinition.ACCESS_TYPE accessType;
   private final File canonicalFile;

   public DiskFileAccess(String filePath, DiskFileDefinition.ACCESS_TYPE accessType) throws ResourceAccessException, IOException {
      this.file = new File(filePath);
      this.canonicalFile = this.file.getCanonicalFile();
      this.accessType = accessType;
      super.attackProtector = this.newPathTraversalProtector(filePath);
   }

   public DiskFileAccess(File file, DiskFileDefinition.ACCESS_TYPE accessType) throws ResourceAccessException, IOException {
      this.file = file;
      this.canonicalFile = file.getCanonicalFile();
      this.accessType = accessType;
      super.attackProtector = this.newPathTraversalProtector(file.getPath());
   }

   public File getFile() {
      return this.file;
   }

   @Override
   protected void trackAPIResourceAccess(WAFAppAPI appAPI) {
      DiskFileResource fileResource = new DiskFileResource(this.canonicalFile);
      DiskFileResourceAccess fileResourceAccess = new DiskFileResourceAccess(
         fileResource,
         this.accessType == DiskFileDefinition.ACCESS_TYPE.CREATE,
         this.accessType == DiskFileDefinition.ACCESS_TYPE.READ,
         this.accessType == DiskFileDefinition.ACCESS_TYPE.UPDATE,
         false
      );
      appAPI.addDiskFileResourceAccess(fileResourceAccess);
   }

   @Override
   protected TypeDefinition getResourceAsTypeDef() {
      return new DiskFileItem(this.canonicalFile, this.accessType);
   }

   private PathTraversalProtector newPathTraversalProtector(String path) throws ResourceAccessException {
      WAFApp app = this.agentProxy.getWAFApp();
      if (app.getAppProtection() != null) {
         AppProtection appProtection = app.getAppProtection();
         HttpAPIAttackProtection pathTraversalProtectionRule = appProtection.getPathTraversalProtection();
         if (pathTraversalProtectionRule != null && pathTraversalProtectionRule.isEnabled()) {
            try {
               return new PathTraversalProtector(this.agentProxy, (ResourceAttackProtection)pathTraversalProtectionRule.getAttackProtection(), path);
            } catch (AttackProtectionException var6) {
               throw new ResourceAccessException(CallErrorCode.ATTACK_PROTECTION_INITIALIZATION_FAILED, var6);
            }
         }
      }

      return null;
   }
}
