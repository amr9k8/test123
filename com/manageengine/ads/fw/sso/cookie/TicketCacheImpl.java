package com.manageengine.ads.fw.sso.cookie;

import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TicketCacheImpl implements TicketCache {
   private static Logger out = Logger.getLogger("ADSLogger");
   protected static HashMap tickets = new HashMap();

   @Override
   public void add(Ticket t) {
      tickets.put(t.ticket, t);
   }

   @Override
   public void close() {
   }

   @Override
   public void delete(String ticket) {
      tickets.remove(ticket);
   }

   @Override
   public Ticket get(String ticket) {
      return (Ticket)tickets.get(ticket);
   }

   @Override
   public void init() {
      out.log(Level.INFO, "Ticket Cache Provider Init called");
   }

   @Override
   public void update(Ticket t) {
      tickets.put(t.ticket, t);
   }
}
