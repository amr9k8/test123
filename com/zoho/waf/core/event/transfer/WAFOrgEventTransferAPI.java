package com.zoho.waf.core.event.transfer;

import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.transfer.error.EventTransferException;

public interface WAFOrgEventTransferAPI {
   String getName();

   void doPush(WAFOrgEvent var1) throws EventTransferException;
}
