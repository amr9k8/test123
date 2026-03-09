package com.zoho.waf.agent.attack;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.WAFQueue;
import com.zoho.waf.util.format.FormatFactory;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class LiveAttackQueue extends WAFQueue<LiveAttack> {
   private static final Logger LOGGER = Logger.getLogger(LiveAttackQueue.class.getName());
   private final WAFAgentProxy agent;

   public LiveAttackQueue(WAFAgentProxy agent, int queueSize) {
      super(queueSize);
      this.agent = agent;
   }

   protected void process(LiveAttack liveAttack) throws WAFAgentServerCallException, WAFAgentException, IOException {
      Collection<LiveAttack> liveAttacks = new ArrayList<>();
      liveAttacks.add(liveAttack);
      this.collectRemainings(liveAttacks);
      LiveAttackSender liveAttackSender = new LiveAttackSender(this.agent, liveAttacks);

      try {
         liveAttackSender.send();
      } catch (WAFAgentException | IOException | WAFAgentServerCallException var5) {
         LOGGER.log(Level.INFO, "Exception occurred while pushing live attacks \"{0}\"", liveAttacks.stream().map(attack -> {
            return attack.getData(FormatFactory.JSON).getOriginal().toString();
         }).collect(Collectors.joining()));
         throw var5;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected void process(Object var1) throws Exception {
      this.process((LiveAttack)var1);
   }
}
