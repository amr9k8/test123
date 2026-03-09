package com.manageengine.ads.fw.onpremise.passwordpolicy;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.authentication.ADSAuthenticator;

public class DefaultPasswordPolicyImpl implements PasswordPolicyAdapter {
   @Override
   public Criteria getMickeyPwdProfileCriteria() {
      return null;
   }

   @Override
   public Criteria getPwdPolicyCriteria() {
      return null;
   }

   @Override
   public boolean skipExpiryNotifier() {
      return !AuthUtil.getUserCredential().getDomainName().equalsIgnoreCase(ADSAuthenticator.ADS_AUTHENTICATION);
   }
}
