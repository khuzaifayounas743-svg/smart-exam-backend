package com.smartexam.backend.service;

import com.smartexam.backend.entity.Course;
import com.smartexam.backend.repository.CourseRepository;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class CourseService {
    private final CourseRepository courseRepository;

    public CourseService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    public List<Course> getAllCourses(Long universityId) {
        return courseRepository.findByDepartment_University_Id(universityId);
    }

    public Optional<Course> getCourseById(Long id) {
        return courseRepository.findById(id);
    }

    public Course addCourse(Course course) {
        if (course.getDepartment() != null && course.getDepartment().getUniversity() != null
                && courseRepository.existsByDepartment_University_IdAndCourseNameIgnoreCase(
                    course.getDepartment().getUniversity().getId(), course.getCourseName())) {
            throw new IllegalArgumentException("Course already exists");
        }
        return courseRepository.save(course);
    }

    public Optional<Course> updateCourse(Long id, Course updatedCourse) {
        return courseRepository.findById(id).map(course -> {
            course.setCourseName(updatedCourse.getCourseName());
            course.setDescription(updatedCourse.getDescription());
            return courseRepository.save(course);
        });
    }

    public boolean deleteCourse(Long id) {
        if (courseRepository.existsById(id)) {
            courseRepository.deleteById(id);
            return true;
        }
        return false;
    }
}
