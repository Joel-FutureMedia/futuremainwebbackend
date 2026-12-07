package com.futuremedia.models;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Entity
@Table(name = "conference_highlights")
public class ConferenceHighlight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private String tag;

    @Column(length = 1000)
    private String summary;

    private String imageUrl;

    private String linkUrl;

    private int sortOrder;

    private boolean active = true;
}
