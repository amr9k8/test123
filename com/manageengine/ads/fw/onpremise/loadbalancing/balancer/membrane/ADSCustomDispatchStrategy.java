package com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane;

import com.predic8.membrane.core.exchange.AbstractExchange;
import com.predic8.membrane.core.exchange.Exchange;
import com.predic8.membrane.core.interceptor.balancer.DispatchingStrategy;
import com.predic8.membrane.core.interceptor.balancer.EmptyNodeListException;
import com.predic8.membrane.core.interceptor.balancer.LoadBalancingInterceptor;
import com.predic8.membrane.core.interceptor.balancer.Node;

public class ADSCustomDispatchStrategy implements DispatchingStrategy {
   public void done(AbstractExchange exc) {
   }

   public Node dispatch(LoadBalancingInterceptor lb) throws EmptyNodeListException {
      return null;
   }

   public Node dispatch(LoadBalancingInterceptor lb, Exchange exc) throws EmptyNodeListException {
      return null;
   }

   public void handleResponse(LoadBalancingInterceptor lb, Exchange exc) {
   }

   public void updateValues() {
   }
}
