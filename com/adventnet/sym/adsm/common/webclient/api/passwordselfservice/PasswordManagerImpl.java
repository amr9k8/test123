package com.adventnet.sym.adsm.common.webclient.api.passwordselfservice;

import com.manageengine.ads.fw.agent.passwordmanager.PasswordManager;
import com.manageengine.adssp.server.selfservice.passwordsync.SSPPasswordSyncManager;
import org.json.JSONObject;

public class PasswordManagerImpl implements PasswordManager {
   private SSPPasswordSyncManager passwordSyncManager = new SSPPasswordSyncManager();

   public Boolean isValidUser(String userName, String domainName, JSONObject remoteAddr) {
      return this.passwordSyncManager.isValidUser(userName, domainName, remoteAddr);
   }

   public boolean isPwdPolicyEnabled(String domainName) {
      return this.passwordSyncManager.isPwdPolicyEnabled(domainName);
   }

   public boolean isHIBPEnabled() {
      return this.passwordSyncManager.isHIBPEnabled();
   }

   public void passwordReset(String userName, String password, String domainName, JSONObject remoteAddr) {
      this.passwordSyncManager.passwordReset(userName, password, domainName, remoteAddr);
   }
}
