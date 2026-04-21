"use client";

import {
  createContext,
  useContext,
  useId,
  type HTMLAttributes,
  type ReactNode,
} from "react";
import { cn } from "@/lib/utils";
import { Label } from "./label";

// ── FormField context ───────────────────────────────────────────────

interface FormFieldContextValue {
  id: string;
  error?: string;
}

const FormFieldContext = createContext<FormFieldContextValue>({ id: "" });

function useFormField() {
  return useContext(FormFieldContext);
}

// ── Components ──────────────────────────────────────────────────────

interface FormFieldProps extends HTMLAttributes<HTMLDivElement> {
  error?: string;
}

function FormField({ error, children, className, ...props }: FormFieldProps) {
  const id = useId();
  return (
    <FormFieldContext.Provider value={{ id, error }}>
      <div className={cn("space-y-2", className)} {...props}>
        {children}
      </div>
    </FormFieldContext.Provider>
  );
}

function FormLabel({
  className,
  required,
  children,
  ...props
}: HTMLAttributes<HTMLLabelElement> & { required?: boolean }) {
  const { id } = useFormField();
  return (
    <Label htmlFor={id} required={required} className={className} {...props}>
      {children}
    </Label>
  );
}

function FormControl({ children }: { children: ReactNode }) {
  const { id } = useFormField();

  // Clone child to inject id — works for simple cases
  return <div id={id}>{children}</div>;
}

function FormMessage({ className, ...props }: HTMLAttributes<HTMLParagraphElement>) {
  const { error } = useFormField();
  if (!error) return null;

  return (
    <p className={cn("text-xs text-red-600", className)} {...props}>
      {error}
    </p>
  );
}

function FormDescription({
  className,
  ...props
}: HTMLAttributes<HTMLParagraphElement>) {
  return (
    <p className={cn("text-xs text-gray-500", className)} {...props} />
  );
}

export { FormField, FormLabel, FormControl, FormMessage, FormDescription, useFormField };
