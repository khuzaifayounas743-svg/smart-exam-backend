package com.smartexam.backend.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "course_offering")
public class CourseOffering {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "offering_id")
    private Long id;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;
    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    private Teacher teacher;
    public Teacher getTeacher() { return teacher; }
    public void setTeacher(Teacher teacher) { this.teacher = teacher; }
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id")
    private Section section;
    public Section getSection() { return section; }
    public void setSection(Section section) { this.section = section; }
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "term_id")
    private AcademicTerm term;
    public AcademicTerm getTerm() { return term; }
    public void setTerm(AcademicTerm term) { this.term = term; }
    @Column(name = "status")
    private String status;
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
