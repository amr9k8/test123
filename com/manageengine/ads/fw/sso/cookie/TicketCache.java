package com.manageengine.ads.fw.sso.cookie;

public interface TicketCache {
   void add(Ticket var1);

   void close();

   void delete(String var1);

   Ticket get(String var1);

   void init();

   void update(Ticket var1);
}
