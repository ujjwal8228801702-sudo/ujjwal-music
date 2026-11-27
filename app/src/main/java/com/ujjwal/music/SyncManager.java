package com.ujjwal.music;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class SyncManager {
    public interface MessageListener { void onMessage(JSONObject message); }
    public interface ConnectCallback { void onResult(boolean connected); }
    public interface PartyListener { void onPartyFound(String name,String address); void onPartyLost(String address); }
    private final Context context;
    private final MessageListener listener;
    private final NsdManager nsd;
    private final ExecutorService io=Executors.newCachedThreadPool();
    private final List<PrintWriter> clients=Collections.synchronizedList(new ArrayList<>());
    private volatile ServerSocket server;
    private volatile Socket clientSocket;
    private volatile boolean host=false,running=false;
    private volatile String lastMessage=null;
    private NsdManager.RegistrationListener registrationListener;
    private NsdManager.DiscoveryListener discoveryListener;
    private PartyListener partyListener;
    private static final String SERVICE_TYPE="_ujjwalparty._tcp.";

    public SyncManager(Context context,MessageListener listener){
        this.context=context.getApplicationContext(); this.listener=listener;
        nsd=(NsdManager)this.context.getSystemService(Context.NSD_SERVICE);
    }
    public boolean isHost(){return host;}

    public boolean startHost(){
        stop();
        try{
            server=new ServerSocket(8988); host=true; running=true;
            io.execute(()->{while(running&&server!=null&&!server.isClosed()){
                try{Socket socket=server.accept();socket.setKeepAlive(true);
                    PrintWriter writer=new PrintWriter(new OutputStreamWriter(socket.getOutputStream()),true);
                    clients.add(writer);String latest=lastMessage;if(latest!=null)writer.println(latest);
                    io.execute(()->readMessages(socket));
                }catch(IOException e){if(running)e.printStackTrace();}
            }});
            NsdServiceInfo service=new NsdServiceInfo();
            service.setServiceName("Ujjwal Music Party");service.setServiceType(SERVICE_TYPE);service.setPort(8988);
            registrationListener=new NsdManager.RegistrationListener(){
                @Override public void onServiceRegistered(NsdServiceInfo info){}
                @Override public void onRegistrationFailed(NsdServiceInfo info,int error){host=false;}
                @Override public void onServiceUnregistered(NsdServiceInfo info){}
                @Override public void onUnregistrationFailed(NsdServiceInfo info,int error){}
            };
            nsd.registerService(service,NsdManager.PROTOCOL_DNS_SD,registrationListener);
            return true;
        }catch(Exception e){stop();return false;}
    }

    public void startDiscovery(PartyListener callback){
        stopDiscovery();partyListener=callback;
        discoveryListener=new NsdManager.DiscoveryListener(){
            @Override public void onDiscoveryStarted(String type){}
            @Override public void onServiceFound(NsdServiceInfo service){
                if(!SERVICE_TYPE.equals(service.getServiceType()))return;
                nsd.resolveService(service,new NsdManager.ResolveListener(){
                    @Override public void onResolveFailed(NsdServiceInfo info,int error){}
                    @Override public void onServiceResolved(NsdServiceInfo info){
                        InetAddress address=info.getHost();
                        if(address!=null&&partyListener!=null&&!host)
                            partyListener.onPartyFound(info.getServiceName(),address.getHostAddress());
                    }
                });
            }
            @Override public void onServiceLost(NsdServiceInfo service){
                if(partyListener!=null)partyListener.onPartyLost(service.getServiceName());
            }
            @Override public void onDiscoveryStopped(String type){}
            @Override public void onStartDiscoveryFailed(String type,int error){stopDiscovery();}
            @Override public void onStopDiscoveryFailed(String type,int error){stopDiscovery();}
        };
        try{nsd.discoverServices(SERVICE_TYPE,NsdManager.PROTOCOL_DNS_SD,discoveryListener);}catch(Exception ignored){}
    }
    private void stopDiscovery(){
        if(discoveryListener!=null){try{nsd.stopServiceDiscovery(discoveryListener);}catch(Exception ignored){}discoveryListener=null;}
        partyListener=null;
    }
    public void join(String address,ConnectCallback callback){
        io.execute(()->{try{
            Socket socket=new Socket();socket.connect(new InetSocketAddress(address,8988),5000);
            socket.setKeepAlive(true);clientSocket=socket;host=false;running=true;
            if(callback!=null)callback.onResult(true);readMessages(socket);return;
        }catch(Exception ignored){running=false;}
        if(callback!=null)callback.onResult(false);});
    }
    private void readMessages(Socket socket){
        try{BufferedReader reader=new BufferedReader(new InputStreamReader(socket.getInputStream()));String line;
            while(running&&(line=reader.readLine())!=null){try{listener.onMessage(new JSONObject(line));}catch(Exception ignored){}}
        }catch(IOException ignored){}finally{if(socket==clientSocket)clientSocket=null;}
    }
    public void send(JSONObject message){
        if(!host||!running)return;String data=message.toString();lastMessage=data;
        synchronized(clients){Iterator<PrintWriter> it=clients.iterator();while(it.hasNext()){
            PrintWriter writer=it.next();writer.println(data);if(writer.checkError())it.remove();
        }}
    }
    public void stop(){
        running=false;host=false;stopDiscovery();
        try{if(registrationListener!=null)nsd.unregisterService(registrationListener);}catch(Exception ignored){}
        registrationListener=null;
        try{if(server!=null)server.close();}catch(Exception ignored){}
        try{if(clientSocket!=null)clientSocket.close();}catch(Exception ignored){}
        server=null;clientSocket=null;clients.clear();lastMessage=null;
    }
}
