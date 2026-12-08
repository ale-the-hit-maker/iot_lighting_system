/*
 *  Extension to leshan-server-demo for application code.
 */

package org.course;


import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.io.PrintWriter;

import org.eclipse.leshan.server.californium.LeshanServer;
import org.eclipse.leshan.server.registration.Registration;
import org.eclipse.leshan.core.response.WriteResponse;
import org.eclipse.leshan.core.response.ReadResponse;
import org.eclipse.leshan.core.response.ObserveResponse;
import org.eclipse.leshan.core.request.WriteRequest;
import org.eclipse.leshan.core.request.ReadRequest;
import org.eclipse.leshan.core.request.ObserveRequest;
import org.eclipse.leshan.core.request.WriteRequest.Mode;
import org.eclipse.leshan.core.node.LwM2mResource;
import org.eclipse.leshan.core.node.LwM2mPath;
import org.eclipse.leshan.core.observation.SingleObservation;


public class RoomControl {
    
    //
    // Static reference to the server.
    //
    private static LeshanServer lwServer;

    
    // FILLED IN -----------------------------------------------
   
    // Declare variables to keep track of the state of the room.

    private static Map<String, Integer> peakPowerMap; // peak power of each registered luminaire
    private static int maxPeakRoomPower; // sum of the peak power of all registered luminaires
    private static int allowedPower; // power limit set by demand response, -1 if not received yet
    private static boolean presence; // presence detected value
    
    // ---------------------------------------------------------
    
    public static void Initialize(LeshanServer server)
    {
	// Register the LWM2M server object for future use
		lwServer = server;
	
	// FILLED IN --------------------------------------
		
	// Initialize the state attributes
		peakPowerMap = new HashMap<>();
		maxPeakRoomPower = 0;
		allowedPower = -1; 
		presence = false;
	// ------------------------------------------------

    }

    // FILLED IN -------------------------------------

    // SUPPORT METHODS    
    private static int calculateDimLevel() {
    	
    	// If we haven't received yet an energetic budget we put the dim level to max
    	// the case 'maxPeakRoomPower == 0' avoids dividing by zero in the operation below,
    	// when we don't have any device registered yet


    	if (allowedPower < 0 || maxPeakRoomPower <= 0) { // if the demandresponse power is less than 0 or the sum of the peak power of all luminaries is less than 0
            return 100; // return 100% as dim level
        }
		// compute the dim level according to maximum room peak power and the allowed power stated by demandResponse
		long dim = (long) allowedPower * 100 / maxPeakRoomPower; // long in order to prevent overflow
		return (int) Math.max(0, Math.min(100, dim)); // always within [0-100]
    }
    
    private static void setDimAll() {
		// Sets the right dim level to all the luminaries
    	
    	int dimLevel = calculateDimLevel(); // calculate new dim level
        for (String endpoint : peakPowerMap.keySet()) { // for each registered luminary
        	
        	// get the registration (address included) of the current luminaire, from its endpoint
            Registration luminaire = lwServer.getRegistrationService().getByEndpoint(endpoint);
            if (luminaire != null) {
            	// writing dim level value on the corresponding resource
                writeInteger(luminaire, Constants.LUMINAIRE_ID, 0, Constants.RES_DIM_LEVEL, dimLevel);
            }   
        }
    	
    }
    
    private static void setPowerAll() {
    	// sets new power state to all luminaries

    	for (String endpoint : peakPowerMap.keySet()) { // for each registered luminary
			// get the registration (address included) of the current luminaire, from its endpoint
            Registration luminaire = lwServer.getRegistrationService().getByEndpoint(endpoint);
            if (luminaire != null) {
            	// writing the power flag value on the corresponding resource
                writeBoolean(luminaire, Constants.LUMINAIRE_ID, 0, Constants.RES_POWER, presence);
            }   
        }
    	
    }
    
    
    private static void showStatus() {
		// print the room status for debugging and demo purposes
    	System.out.println("--- Room status ---");
        System.out.println("Presence: " + presence);
        System.out.println("Luminaires (W): " + peakPowerMap);
        System.out.println("Maximum peak room power: " + maxPeakRoomPower + " W");
        System.out.println("Allowed power: " + (allowedPower < 0 ? "no limit" : allowedPower + " W"));
        System.out.println("Dim level: " + calculateDimLevel() + "%");
    }
    
   
    // --------------------------------------------------------------------------------------------------------
    
    
    
    
    private static ObserveResponse observe(Registration registration, int objectId, int instanceId, int resourceId) throws InterruptedException {
		
    	ObserveRequest request = new ObserveRequest(objectId, instanceId, resourceId);
        ObserveResponse response = lwServer.send(registration, request, 1000);
    	
    	return response;
    }
    
    
    
    
    
    public synchronized static void handleRegistration(Registration registration)
    {
        // Check which objects are available.
        Map<Integer,org.eclipse.leshan.core.LwM2m.Version> supportedObject = registration.getSupportedObject();

        if (supportedObject.get(Constants.PRESENCE_DETECTOR_ID) != null) {
	    	System.out.println("Presence Detector");

	    // FILLED IN -----------------------------------------------
	  
	    // Process the registration of a new Presence Detector.
	    
	    // Observe the presence state: in order to know the current value
		try {
		    ObserveResponse response = observe(registration, Constants.PRESENCE_DETECTOR_ID, 0, Constants.RES_PRESENCE);
		    if (response != null && response.isSuccess()) { // if the observe went well the response contains already the current value of presence
		        presence = (Boolean) ((LwM2mResource) response.getContent()).getValue(); // update current value of presence
		    }   
		} catch (Exception e) {
		    System.out.println("Observe request failed for Presence Detector.");
		}
	    
	    // ---------------------------------------------------------
        }

        if (supportedObject.get(Constants.LUMINAIRE_ID) != null) {
			System.out.println("Luminaire");

	    // FILLED IN --------------------------------------------------

	    // Process the registration of a new Luminaire.
	    
	    // Store the peak power in the Map
		int peakPower = Math.max(0, readInteger(registration, Constants.LUMINAIRE_ID, 0, Constants.RES_PEAK_POWER)); // read peakPower value ignoring negative numbers
        peakPowerMap.put(registration.getEndpoint(), peakPower); // register in Map
        maxPeakRoomPower += peakPower; // update the PeakRoomPower attribute (sum of all the peak powers of the registered luminaries)

	    // ------------------------------------------------------------
        }

        if (supportedObject.get(Constants.DEMAND_RESPONSE_ID) != null) {
	    System.out.println("Demand Response");
	    //
	    // The registerDemandResponse() method contains example code
	    // on how handle a registration.
	    allowedPower = registerDemandResponse(registration);
        }

        // The new device may change the state of all luminaires.
        // The dim level goes first so they never switch on above the limit.
        setDimAll(); // update dim levels
        setPowerAll(); // switch on the new luminarie if there's someone in the room
        showStatus(); // print the new room status
        
    }
    

    public synchronized static void handleDeregistration(Registration registration)
    {
	// FILLED IN ------------------------------------------------

	// The device identified by the given registration will
	// disappear.  Update the state accordingly.
    	
	// remove() returns null if the device was not a luminaire
    Integer peakPower = peakPowerMap.remove(registration.getEndpoint());
    if (peakPower != null) { // if device was a luminaire
        maxPeakRoomPower -= peakPower; // detract the luminarie power from the total
        // Fewer luminaires share the allowed power
        setDimAll(); // update dim levels
        showStatus(); // print the new room status
    }
    		
    	
    // ----------------------------------------------------------
    }
    
    public synchronized static void handleObserveResponse(SingleObservation observation,
					     Registration registration,
					     ObserveResponse response)
    {
        if (registration != null && observation != null && response != null) {
        	
	    // FILLED IN -------------------------------------------------
        	
	    // When the registration and observation are known,
	    // process the value contained in the response.
	    
	    	// presence changed: switch all luminaires on or off accordingly
	        LwM2mPath path = observation.getPath();
	        if (path.getObjectId() == Constants.PRESENCE_DETECTOR_ID
	                && path.getResourceId() == Constants.RES_PRESENCE) { // if the observed resource is the presence detector and has the info of presence
	            presence = (Boolean) ((LwM2mResource) response.getContent()).getValue(); // update current presence value
	            setPowerAll(); // update power of luminaries
	            showStatus(); // print the new room status
	        }   
	            
	        // Power limit changed: dim all luminaires (-1 means another resource changed)
	        int newPowerBudget = observedDemandResponse(observation, response); // get new power budget
	        if (newPowerBudget != -1) {
	            allowedPower = newPowerBudget; // update current allowed power accordingly
	            setDimAll(); // update the dim level of the luminaries
	            showStatus(); // print the new room status
	        }  
        
        // ------------------------------------------------------------
        	
        }
    }


    // Support functions for reading and writing resources of
    // certain types.

    // Returns the current power budget.
    private static int registerDemandResponse(Registration registration)
    {
	int powerBudget = readInteger(registration,
				      Constants.DEMAND_RESPONSE_ID,
				      0,
				      Constants.RES_TOTAL_BUDGET);
	System.out.println("Power budget is " + powerBudget);
	// Observe the total budget information for updates.
	try {
	    ObserveRequest obRequest =
		new ObserveRequest(Constants.DEMAND_RESPONSE_ID,
				   0,
				   Constants.RES_TOTAL_BUDGET);
	    System.out.println(">>ObserveRequest created << ");
	    ObserveResponse coResponse =
		lwServer.send(registration, obRequest, 1000);
	    System.out.println(">>ObserveRequest sent << ");
	    if (coResponse == null) {
		System.out.println(">>ObserveRequest null << ");
	    }
	}
	catch (Exception e) {
	    System.out.println("Observe request failed for Demand Response.");
	}
	return powerBudget;
    }

    // If the response contains a new power budget, it returns that value.
    // Otherwise, it returns -1.
    private static int observedDemandResponse(SingleObservation observation,
					      ObserveResponse response)
    {
	// Alternative code:
	// String obsRes = observation.getPath().toString();
	// if (obsRes.equals("/33002/0/30005")) 
	LwM2mPath obsPath = observation.getPath();
	if ((obsPath.getObjectId() == Constants.DEMAND_RESPONSE_ID) &&
	    (obsPath.getResourceId() == Constants.RES_TOTAL_BUDGET)) {
	    String strValue = ((LwM2mResource)response.getContent()).getValue().toString();
	    try {
		int newPowerBudget = Integer.parseInt(strValue);

		return newPowerBudget;
	    }
	    catch (Exception e) {
		System.out.println("Exception in reading demand response:" + e.getMessage());
	    }	       
	}
	return -1;
    }
    
    
    private static int readInteger(Registration registration, int objectId, int instanceId, int resourceId)
    {
        try {
	    ReadRequest request = new ReadRequest(objectId, instanceId, resourceId);
	    ReadResponse cResponse = lwServer.send(registration, request, 5000);
	    if (cResponse.isSuccess()) {
		String sValue = ((LwM2mResource)cResponse.getContent()).getValue().toString();
		try {
		    int iValue = Integer.parseInt(((LwM2mResource)cResponse.getContent()).getValue().toString());
		    return iValue;
		}
		catch (Exception e) {
		}
		float fValue = Float.parseFloat(((LwM2mResource)cResponse.getContent()).getValue().toString());
		return (int)fValue;
	    } else {
		return 0;
	    }
        }
        catch (Exception e) {
	    System.out.println(e.getMessage());
	    System.out.println("readInteger: exception");
	    return 0;
        }
    }
    
    private static String readString(Registration registration, int objectId, int instanceId, int resourceId)
    {
        try {
	    ReadRequest request = new ReadRequest(objectId, instanceId, resourceId);
	    ReadResponse cResponse = lwServer.send(registration, request, 1000);
	    if (cResponse.isSuccess()) {
		String value = ((LwM2mResource)cResponse.getContent()).getValue().toString();
		return value;
	    } else {
		return "";
	    }
        }
        catch (Exception e) {
	    System.out.println(e.getMessage());
	    System.out.println("readString: exception");
	    return "";
        }
    }
    
    private static void writeInteger(Registration registration, int objectId, int instanceId, int resourceId, int value)
    {
	try {
	    WriteRequest request = new WriteRequest(objectId, instanceId, resourceId, value);
	    WriteResponse cResponse = lwServer.send(registration, request, 1000);
	    if (cResponse.isSuccess()) {
		System.out.println("writeInteger: Success");
	    } else {
		System.out.println("writeInteger: Failed, " + cResponse.toString());
	    }
	}
	catch (Exception e) {
	    System.out.println(e.getMessage());
	    System.out.println("writeInteger: exception");
	}
    }
    
    private static void writeString(Registration registration, int objectId, int instanceId, int resourceId, String value)
    {
	try {
	    WriteRequest request = new WriteRequest(objectId, instanceId, resourceId, value);
	    WriteResponse cResponse = lwServer.send(registration, request, 1000);
	    if (cResponse.isSuccess()) {
		System.out.println("writeString: Success");
	    } else {
		System.out.println("writeString: Failed, " + cResponse.toString());
	    }
	}
	catch (Exception e) {
	    System.out.println(e.getMessage());
	    System.out.println("writeString: exception");
	}
    }
    
    private static void writeBoolean(Registration registration, int objectId, int instanceId, int resourceId, boolean value)
    {
	try {
	    WriteRequest request = new WriteRequest(objectId, instanceId, resourceId, value);
	    WriteResponse cResponse = lwServer.send(registration, request, 1000);
	    if (cResponse.isSuccess()) {
		System.out.println("writeBoolean: Success");
	    } else {
		System.out.println("writeBoolean: Failed, " + cResponse.toString());
	    }
	}
	catch (Exception e) {
	    System.out.println(e.getMessage());
	    System.out.println("writeBoolean: exception");
	}
    }
    
}
