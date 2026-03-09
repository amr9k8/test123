package com.zoho.waf.agent.attack;

import com.zoho.waf.agent.WAFAgent;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.call.WAFAgentServerPostCall;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.constant.CommonConstant;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.FormatFactory;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.Collection;
import org.json.JSONObject;
import org.json.JSONWriter;

public class LiveAttackSender extends WAFAgentServerPostCall {
   private final Collection<LiveAttack> liveAttacks;

   public LiveAttackSender(WAFAgentProxy agent, Collection<LiveAttack> liveAttacks) {
      super(agent, "/waf/agent/liveAttack");
      this.liveAttacks = liveAttacks;
   }

   private void initHeaders() {
      this.addJsonRequestContentTypeHeader();
   }

   private void initParams() {
      this.addPortalIdToQueryParam();
      this.addAppIdToQueryParam();
      WAFAgent agent = this.getAgentProxy().getWAFAgent();
      this.addQueryParam("agentIP", agent.getIp());
   }

   @Override
   protected void writeBody(OutputStream os) throws IOException, GeneralException {
      OutputStreamWriter outputStreamWriter = new OutputStreamWriter(os, CommonConstant.STD_CHARSET);
      JSONWriter jsonWriter = new JSONWriter(outputStreamWriter);
      jsonWriter.array();

      for (LiveAttack liveAttack : this.liveAttacks) {
         JSONObject liveAttackObj = (JSONObject)liveAttack.getData(FormatFactory.JSON).getOriginal();
         jsonWriter.value(liveAttackObj);
      }

      jsonWriter.endArray();
      outputStreamWriter.flush();
   }

   public void send() throws IOException, WAFAgentServerCallException, WAFAgentException {
      this.initHeaders();
      this.initParams();
      this.doCall();
   }
}
