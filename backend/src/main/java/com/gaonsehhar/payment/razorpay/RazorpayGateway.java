package com.gaonsehhar.payment.razorpay;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaonsehhar.common.ApiException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Thin client for the Razorpay Orders API (https://api.razorpay.com/v1/orders). */
@Component
public class RazorpayGateway {
  private static final URI ORDERS=URI.create("https://api.razorpay.com/v1/orders");
  private final RazorpayProperties props;
  private final ObjectMapper mapper;
  private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

  public RazorpayGateway(RazorpayProperties props, ObjectMapper mapper){this.props=props;this.mapper=mapper;}

  /** Creates a Razorpay order for the amount in paise and returns its id (order_...). */
  public String createOrder(long amountPaise, String receipt, Map<String,String> notes) {
    try {
      String body=mapper.writeValueAsString(Map.of("amount",amountPaise,"currency","INR","receipt",receipt,"notes",notes));
      String auth=Base64.getEncoder().encodeToString((props.keyId()+":"+props.keySecret()).getBytes(StandardCharsets.UTF_8));
      HttpRequest request=HttpRequest.newBuilder(ORDERS).timeout(Duration.ofSeconds(20))
        .header("Authorization","Basic "+auth).header("Content-Type","application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
      HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString());
      JsonNode json=mapper.readTree(response.body());
      if(response.statusCode()/100==2 && json.hasNonNull("id")) return json.get("id").asText();
      throw new ApiException(HttpStatus.BAD_GATEWAY,"Razorpay: "+json.path("error").path("description").asText("could not create payment order"));
    } catch(ApiException e) { throw e; }
    catch(InterruptedException e) { Thread.currentThread().interrupt(); throw new ApiException(HttpStatus.BAD_GATEWAY,"Razorpay request interrupted"); }
    catch(Exception e) { throw new ApiException(HttpStatus.BAD_GATEWAY,"Could not reach Razorpay: "+e.getMessage()); }
  }
}
