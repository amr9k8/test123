package com.manageengine.ads.fw.iprestriction;

import java.net.InetAddress;

public interface IPRestrictionAdapter {
   boolean isOtherInternalRequest(InetAddress var1) throws Exception;
}
