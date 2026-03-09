package com.zoho.waf.agent.stats;

import com.zoho.waf.api.http.HttpAPIAccess;
import com.zoho.waf.api.http.HttpAPIFileUpload;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.http.WAFStatus;
import com.zoho.waf.api.ma.FileScanResult;
import com.zoho.waf.api.ma.MalwareDetails;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.type.Useragent;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.stats.Measurement;
import com.zoho.waf.util.stats.StatsKeyBase;
import java.util.Collection;
import java.util.Objects;

public class HttpAPIAccessStat extends StatsKeyBase {
   public final String path;
   public final String method;
   public final String actionParam;
   public final WAFStatus wafStatus;
   public final AttackMeta attack;
   public final String deviceType;
   public final String browser;
   public final Integer status;
   public final String mimeType;
   public final String extension;
   public final String malware;

   public HttpAPIAccessStat(HttpAPIAccess httpAPIAccess, boolean wafStatusOnly) {
      super(httpAPIAccess.getStartTime());
      this.wafStatus = httpAPIAccess.getStatus();
      String path = null;
      String method = null;
      String actionParam = null;
      AttackMeta attack = null;
      Integer status = null;
      String mimeType = null;
      String extension = null;
      String malware = null;
      String deviceType = null;
      String browser = null;
      if (!wafStatusOnly) {
         WAFAppHttpAPI httpAPIRule = httpAPIAccess.getHttpAPIRule();
         if (httpAPIRule != null) {
            path = httpAPIRule.getPath();
            method = httpAPIRule.getMethod();
            if (httpAPIRule.getActualActionParamName() != null && httpAPIRule.getActualActionParamValue() != null) {
               actionParam = StringUtil.combineStrings("=", httpAPIRule.getActualActionParamName(), httpAPIRule.getActualActionParamValue());
            }
         }

         if (this.wafStatus == WAFStatus.blocked) {
            attack = this.getFirstAttack(httpAPIAccess.getBlockedAttacks());
         } else if (this.wafStatus == WAFStatus.suspected) {
            attack = this.getFirstAttack(httpAPIAccess.getSuspectedAttacks());
         } else if (this.wafStatus == WAFStatus.allowed) {
            attack = this.getFirstAttack(httpAPIAccess.getAllowedAttacks());
         }

         status = httpAPIAccess.getResponse().getStatus();
         HttpAPIFileUpload httpAPIFileUpload = httpAPIAccess.getFileUploads() != null ? httpAPIAccess.getFileUploads().stream().filter(fileUpload -> {
            return fileUpload.getFileScanResult() != null && fileUpload.getFileScanResult().status() == FileScanResult.Status.MALWARE_DETECTED;
         }).findFirst().orElse(null) : null;
         if (httpAPIFileUpload != null) {
            mimeType = httpAPIFileUpload.getValidatedUploadedFile().getDetectedContentType();
            extension = httpAPIFileUpload.getValidatedUploadedFile().getFileExtension();
            MalwareDetails malwareDetails = httpAPIFileUpload.getFileScanResult().getMalwareDetails();
            malware = malwareDetails.getMalwareName();
         }

         if (httpAPIAccess.getHttpAPI() != null && httpAPIAccess.getHttpAPI().getUserAgent() != null) {
            Useragent userAgent = httpAPIAccess.getHttpAPI().getUserAgent();
            browser = userAgent.getBrowserName();
            deviceType = userAgent.getDeviceType();
         }
      }

      this.path = path;
      this.method = method;
      this.actionParam = actionParam;
      this.attack = attack;
      this.mimeType = mimeType;
      this.extension = extension;
      this.status = status;
      this.malware = malware;
      this.browser = browser;
      this.deviceType = deviceType;
   }

   private AttackMeta getFirstAttack(Collection<AttackMeta> attacks) {
      return attacks != null ? attacks.iterator().next() : null;
   }

   @Override
   public int hash() {
      return HashCodeUtil.hash(
         this.startTimestamp,
         this.path,
         this.method,
         this.actionParam,
         HashCodeUtil.hash(this.wafStatus),
         HashCodeUtil.hash(this.attack),
         HashCodeUtil.hashCode(this.status),
         this.mimeType,
         this.extension,
         this.malware,
         this.browser,
         this.deviceType
      );
   }

   @Override
   public boolean equal(Object o) {
      if (this == o) {
         return true;
      } else if (o != null && this.getClass() == o.getClass()) {
         HttpAPIAccessStat that = (HttpAPIAccessStat)o;
         if (this.startTimestamp != that.startTimestamp) {
            return false;
         } else if (!Objects.equals(this.path, that.path)) {
            return false;
         } else if (!Objects.equals(this.method, that.method)) {
            return false;
         } else if (!Objects.equals(this.actionParam, that.actionParam)) {
            return false;
         } else if (this.wafStatus != that.wafStatus) {
            return false;
         } else if (this.attack != that.attack) {
            return false;
         } else if (!Objects.equals(this.deviceType, that.deviceType)) {
            return false;
         } else if (!Objects.equals(this.browser, that.browser)) {
            return false;
         } else if (!Objects.equals(this.status, that.status)) {
            return false;
         } else if (!Objects.equals(this.mimeType, that.mimeType)) {
            return false;
         } else {
            return !Objects.equals(this.extension, that.extension) ? false : Objects.equals(this.malware, that.malware);
         }
      } else {
         return false;
      }
   }

   public AgentStatMeasurement getMeasurement() {
      return AgentStatMeasurement.HTTP_API;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Measurement getMeasurement() {
      return this.getMeasurement();
   }
}
