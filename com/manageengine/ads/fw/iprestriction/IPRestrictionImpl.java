package com.manageengine.ads.fw.iprestriction;

import java.net.InetAddress;

public class IPRestrictionImpl implements IPRestrictionAdapter {
   @Override
   public boolean isOtherInternalRequest(InetAddress reqAdd) throws Exception {
      return false;
   }
}
