package com.manageengine.ads.fw.onpremise.passwordpolicy;

import com.adventnet.ds.query.Criteria;

public interface PasswordPolicyAdapter {
   Criteria getMickeyPwdProfileCriteria();

   Criteria getPwdPolicyCriteria();

   boolean skipExpiryNotifier();
}
