DO $$
DECLARE
    owner_id text := gen_random_uuid()::text;
    removed uuid := gen_random_uuid();
    retained uuid := gen_random_uuid();
    program uuid;
    exercise uuid := gen_random_uuid();
    relation text;
    key_column text;
    surviving_ids uuid[];
BEGIN
    INSERT INTO users(id, gender, weight_kg) VALUES (owner_id, 'male', 80);
    INSERT INTO exercise_categories(id, name) VALUES (919130, 'Cascade test');
    INSERT INTO exercises(id, category_id, name, measurement_type) VALUES (exercise, 919130, 'Press', 'reps');
    -- Use the same UUID across independent tables to check both trees after deletion.
    FOREACH program IN ARRAY ARRAY[removed, retained] LOOP
        INSERT INTO training_programs(id, user_id, title, duration_weeks) VALUES (program, owner_id, 'Program', 1);
        INSERT INTO training_program_phases VALUES (program, 0, 'Phase', 1);
        INSERT INTO workout_templates(id, program_id, title, exercises) VALUES (program, program, 'Template', '[]');
        INSERT INTO workouts(id, user_id, program_id, template_id, title, scheduled_date, started_at, finished_at)
            VALUES (program, owner_id, program, program, 'Workout', current_date, now(), now());
        INSERT INTO planned_supersets VALUES (program, program);
        INSERT INTO planned_exercises(id, workout_id, exercise_id, position, superset_id)
            VALUES (program, program, exercise, 0, program);
        INSERT INTO planned_sets(id, planned_exercise_id, position, set_kind) VALUES (program, program, 0, 'working');
        INSERT INTO exercise_executions(id, workout_id, planned_exercise_id, actual_exercise_id, outcome, position)
            VALUES (program, program, program, exercise, 'performed', 0);
        INSERT INTO set_executions(id, exercise_execution_id, planned_set_id, outcome, position, set_kind, reps)
            VALUES (program, program, program, 'performed', 0, 'working', 10);
        INSERT INTO progress_exercise_workouts(user_id, workout_id, exercise_id, workout_started_at, metric_type, lifted_volume_kg)
            VALUES (owner_id, program, exercise, now(), 'reps', 0);
        INSERT INTO progress_exercise_sets(set_id, user_id, workout_id, exercise_id, workout_title, workout_started_at,
                                          exercise_position, set_position, set_kind, metric_type)
            VALUES (program, owner_id, program, exercise, 'Workout', now(), 0, 0, 'working', 'reps');
        INSERT INTO outbox_messages(id, event_type, occurred_at, payload)
            VALUES (program, 'workout.completed', now(), jsonb_build_object('user_id', owner_id, 'workout_id', program));
        INSERT INTO discarded_workout_starts(user_id, start_key, start_signature, program_id)
            VALUES (owner_id, program, program::text || '||default', program);
    END LOOP;
    INSERT INTO program_replacements VALUES (owner_id, 'replace', removed, retained, now());

    DELETE FROM training_programs WHERE id = removed;

    FOR relation, key_column IN VALUES
        ('training_programs','id'), ('training_program_phases','program_id'), ('workout_templates','id'),
        ('workouts','id'), ('planned_supersets','id'), ('planned_exercises','id'), ('planned_sets','id'),
        ('exercise_executions','id'), ('set_executions','id'), ('progress_exercise_workouts','workout_id'),
        ('progress_exercise_sets','set_id'), ('outbox_messages','id'), ('discarded_workout_starts','start_key')
    LOOP
        EXECUTE format('SELECT array_agg(%1$I) FROM %2$I WHERE %1$I IN ($1,$2)', key_column, relation)
            INTO surviving_ids USING removed, retained;
        IF surviving_ids IS DISTINCT FROM ARRAY[retained] THEN
            RAISE EXCEPTION 'Unexpected surviving IDs in %: %', relation, surviving_ids;
        END IF;
    END LOOP;
    IF EXISTS (SELECT FROM program_replacements WHERE user_id = owner_id)
       OR NOT EXISTS (SELECT FROM exercises WHERE id = exercise) THEN
        RAISE EXCEPTION 'Program deletion did not respect shared data ownership';
    END IF;
END
$$;
