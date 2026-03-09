package com.manageengine.ads.fw.onpremise.roboupdate.deltaagent;

import com.zoho.delta.agent.AgentInputProvider;
import com.zoho.delta.agent.PatchInfo;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.List;

public class DeltaAgentInputProviderImpl implements AgentInputProvider {
   public boolean getConsentForImportCertificate(X509Certificate x509Certificate) {
      return false;
   }

   public LocalDateTime getScheduleTime(LocalDateTime localDateTime, SimpleDateFormat simpleDateFormat) {
      return null;
   }

   public boolean getSelfSignedPatchConsent(PatchInfo patchInfo) {
      return false;
   }

   public boolean getHotswapConsent(List<PatchInfo> list) {
      return false;
   }

   public boolean haltAgent() {
      return false;
   }

   public boolean getEULAConsentForPatch(PatchInfo patchInfo) {
      return false;
   }
}
