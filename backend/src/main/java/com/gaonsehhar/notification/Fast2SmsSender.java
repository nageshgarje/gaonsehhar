package com.gaonsehhar.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaonsehhar.billing.PhoneNumbers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/** SMS to Indian mobile numbers through Fast2SMS (Quick SMS route). Enable with SMS_PROVIDER=fast2sms. */
@Component
@ConditionalOnExpression("${app.notifications.sms.enabled:false} and '${app.notifications.sms.provider:textbelt}'=='fast2sms'")
public class Fast2SmsSender implements NotificationSender {
  private final ObjectMapper mapper;
  private final String apiKey;
  private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

  public Fast2SmsSender(ObjectMapper mapper, @Value("${app.notifications.sms.api-key:}") String apiKey) {
    this.mapper=mapper; this.apiKey=apiKey;
  }

  @Override public NotificationChannel channel(){return NotificationChannel.SMS;}

  @Override
  public NotificationResult send(NotificationMessage message) {
    if(apiKey.isBlank()) return NotificationResult.failed("Fast2SMS API key is not configured (SMS_API_KEY)");
    String number=PhoneNumbers.normalize(message.recipient());
    if(number==null) return NotificationResult.failed("Not a valid Indian mobile number");
    try {
      String body=mapper.writeValueAsString(new Request("q",message.message(),"0",number));
      HttpRequest request=HttpRequest.newBuilder(URI.create("https://www.fast2sms.com/dev/bullhorn"))
        .timeout(Duration.ofSeconds(20))
        .header("authorization",apiKey).header("Content-Type","application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
      JsonNode json=mapper.readTree(http.send(request,HttpResponse.BodyHandlers.ofString()).body());
      return json.path("return").asBoolean(false)
        ? NotificationResult.delivered(json.path("request_id").asText())
        : NotificationResult.failed(json.path("message").isArray() ? json.path("message").path(0).asText() : json.path("message").asText("Fast2SMS rejected request"));
    } catch(Exception exception) {
      return NotificationResult.failed(exception.getMessage());
    }
  }
  private record Request(String route, String message, String flash, String numbers){}
}
