package murraco.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class UserDataDTO {

  @Schema
  @NotBlank
  @Size(min = 4, max = 255, message = "Minimum username length: 4 characters")
  private String username;

  @Schema
  @NotBlank
  @Email
  private String email;

  @Schema
  @NotBlank
  @Size(min = 8, message = "Minimum password length: 8 characters")
  private String password;

}
