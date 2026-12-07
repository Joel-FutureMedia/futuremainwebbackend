package com.futuremedia.models;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Entity
@Table(name = "insight_settings")
public class InsightSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String landingTitle;
    private String landingTag;

    @Column(length = 2000)
    private String landingBody;

    private String period;
    private String audienceLabel;
    private String engagementLabel;
    private String playsLabel;

    @Column(length = 500)
    private String sourceLine;
}
