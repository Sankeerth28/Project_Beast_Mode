package com.example

import com.example.core.ExerciseTrackingTypes
import com.example.data.db.WorkoutSetEntity
import org.junit.Assert.*
import org.junit.Test

class Phase631WorkoutDurationTest {
 @Test fun effort(){
  val s=WorkoutSetEntity(sessionId=1,exerciseId="sample",exerciseName="sample",primaryMuscle="",loadType="",exerciseOrder=1,setNumber=1,weightKg=10.0,reps=8,trackingType="INDEPENDENT_WEIGHTS")
  assertEquals(160.0,ExerciseTrackingTypes.computeSetTonnageKg(s),0.0)
  val t=s.copy(trackingType="ISOMETRIC_HOLD",durationSec=35,reps=0)
  assertTrue(ExerciseTrackingTypes.hasLoggedEffort(t))
  assertEquals(0.0,ExerciseTrackingTypes.computeSetTonnageKg(t),0.0)
 }

 @Test fun plannedDurationIsNotLoggedEffort() {
  val set = WorkoutSetEntity(
   sessionId = 1, exerciseId = "plank", exerciseName = "Plank", primaryMuscle = "core",
   loadType = "", exerciseOrder = 1, setNumber = 1, trackingType = "ISOMETRIC_HOLD",
   targetDurationSec = 60
  )
  assertTrue(ExerciseTrackingTypes.requiresActualDuration(set))
  assertFalse(ExerciseTrackingTypes.hasLoggedEffort(set))
  val recorded = set.copy(durationSec = 23, isCompleted = true)
  assertFalse(ExerciseTrackingTypes.requiresActualDuration(recorded))
  assertEquals(23, ExerciseTrackingTypes.effectiveDurationSec(recorded))
  assertEquals(60, recorded.targetDurationSec)
 }
}
