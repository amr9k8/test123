package com.adventnet.rss.impl;

import com.adventnet.rss.core.ChannelGroupIF;
import com.adventnet.rss.core.ChannelIF;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class ChannelGroup implements ChannelGroupIF, Serializable {
   private long id;
   private String title;
   private Collection channels;
   private ChannelGroupIF parent;
   private List children;

   public ChannelGroup() {
      this("[Unknown title]");
   }

   public ChannelGroup(String title) {
      this(IdGenerator.getInstance().getId(), null, title);
   }

   public ChannelGroup(long id, String title) {
      this(id, null, title);
   }

   public ChannelGroup(long id, ChannelGroupIF parent, String title) {
      this.id = id;
      this.title = title;
      this.channels = new ArrayList();
      this.parent = parent;
      this.children = new ArrayList();
   }

   public long getId() {
      return this.id;
   }

   public void setId(long id) {
      this.id = id;
   }

   public String getTitle() {
      return this.title;
   }

   public void setTitle(String title) {
      this.title = title;
   }

   public void add(ChannelIF channel) {
      this.channels.add(channel);
   }

   public void remove(ChannelIF channel) {
      this.channels.remove(channel);
   }

   public Collection getAll() {
      return this.channels;
   }

   public ChannelIF getById(long id) {
      for (ChannelIF channel : this.channels) {
         if (channel.getId() == id) {
            return channel;
         }
      }

      return null;
   }

   public ChannelGroupIF getParent() {
      return this.parent;
   }

   public void setParent(ChannelGroupIF parent) {
      this.parent = parent;
   }

   public Collection getChildren() {
      return this.children;
   }

   public void addChild(ChannelGroupIF child) {
      this.children.add(child);
      child.setParent(this);
   }

   public void removeChild(ChannelGroupIF child) {
      this.children.remove(child);
   }

   public String toString() {
      return "[ChannelGroup (" + this.id + ")]";
   }
}
